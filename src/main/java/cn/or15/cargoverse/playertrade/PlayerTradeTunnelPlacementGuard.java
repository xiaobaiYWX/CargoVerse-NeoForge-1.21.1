package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** Rejects only a newly placed bridge, before either active network can acquire it. */
final class PlayerTradeTunnelPlacementGuard {
    private enum Decision { CLEAR, CONFLICT, UNCONFIRMED }
    private final Map<BlockPos, UUID> rejected = new LinkedHashMap<>();

    boolean pending(BlockPos pos) { return rejected.containsKey(pos); }
    boolean hasPending() { return !rejected.isEmpty(); }
    void removed(BlockPos pos) { rejected.remove(pos); }

    boolean placed(ServerLevel level, BlockPos pos, UUID player, PlayerTradeLogisticsNetwork network) {
        if (!pending(pos) && conflicts(level, pos, network) == Decision.CLEAR) return false;
        if (!pending(pos) || player != null) rejected.put(pos.immutable(), player);
        return true;
    }

    private Decision conflicts(ServerLevel level, BlockPos placed, PlayerTradeLogisticsNetwork network) {
        if (network.activeNetworkCount() < 2 || !PlayerTradeFacilityAccess.isStatic(level, placed)) return Decision.CLEAR;
        var geometry = PlayerTradeTunnelConnections.placementView(level, placed);
        var owners = new HashSet<UUID>();
        var visited = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(placed);
        // Walk only the unclaimed piece of a route. Claimed tunnels and actual
        // terminal ports are boundaries, never relays through an existing network.
        // This also covers several blocks placed before the next network update.
        while (!queue.isEmpty() && visited.size() < PlayerTradeLogisticsNetwork.MAX_NODES) {
            var pos = queue.removeFirst();
            if (!visited.add(pos) || !pos.equals(placed) && pending(pos)
                || !PlayerTradeFacilityAccess.isStatic(level, pos)) continue;
            var shape = PlayerTradeTunnelConnections.effective(geometry, pos);
            if (shape == null) continue;
            var owner = network.ownerAt(pos);
            if (!pos.equals(placed) && network.isActive(owner)) {
                owners.add(owner);
                if (owners.size() > 1) return owners.stream().anyMatch(network::ownershipUnconfirmed) ? Decision.UNCONFIRMED : Decision.CONFLICT;
                continue;
            }
            for (var next : PlayerTradeTunnelConnections.candidates(pos, shape)) {
                if (!PlayerTradeLogisticsEndpoints.loaded(level, next) || pending(next)) continue;
                var other = PlayerTradeTunnelConnections.effective(geometry, next);
                if (PlayerTradeTunnelConnections.linked(pos, shape, next, other)) {
                    if (!visited.contains(next)) queue.addLast(next);
                    continue;
                }
                var direction = Direction.fromDelta(next.getX() - pos.getX(), next.getY() - pos.getY(), next.getZ() - pos.getZ());
                if (direction == null || !shape.planarPort(direction)
                    || !PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next), direction.getOpposite())) continue;
                var entity = PlayerTradeLogisticsEndpoints.resolve(level, next);
                UUID id = entity instanceof PlayerTradePointBlockEntity core && core.isOpen() ? core.tradePointId()
                    : entity instanceof PlayerTradePointBoundComponent component
                        && component.tradePointId() != null && component.tradePointId().equals(network.ownerAt(entity.getBlockPos()))
                        ? component.tradePointId() : null;
                if (network.isActive(id)) owners.add(id);
                if (owners.size() > 1) return owners.stream().anyMatch(network::ownershipUnconfirmed) ? Decision.UNCONFIRMED : Decision.CONFLICT;
            }
        }
        return Decision.CLEAR;
    }

    void flush(ServerLevel level, PlayerTradeLogisticsNetwork network) {
        for (var entry : new ArrayList<>(rejected.entrySet())) {
            var pos = entry.getKey();
            var decision = conflicts(level, pos, network);
            if (decision == Decision.UNCONFIRMED) continue;
            rejected.remove(pos);
            if (decision == Decision.CLEAR) {
                // The other core may have stopped, or a prior cut released an
                // orphan branch. Re-admit this still-present new block normally.
                if (PlayerTradeTunnelConnections.at(level, pos) != null) network.changed(level, pos);
                continue;
            }
            // Placement events can still be inside NeoForge's block snapshots.
            // Defer the native break/drop until this safe server update, and never
            // cancel placement as well (which would both refund and drop an item).
            if (!level.destroyBlock(pos, true)) continue;
            var player = entry.getValue() == null ? null : level.getServer().getPlayerList().getPlayer(entry.getValue());
            if (player != null) player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.network_bridge_broken"), true);
        }
    }
}
