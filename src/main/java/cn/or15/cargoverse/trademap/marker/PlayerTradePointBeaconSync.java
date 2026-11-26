package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

/** Publishes the trade-point marker of a bound tower. */
public final class PlayerTradePointBeaconSync {
    public static void update(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        if (!beacon.beaconBroadcasting()) {
            suspend(level, beacon);
            return;
        }
        if (!PlayerTradeBeaconBlock.isComplete(level, beacon.getBlockPos(), beacon.getBlockState())) return;
        BlockPos previousPosition = beacon.publishedBeaconPosition();
        if (previousPosition != null && !previousPosition.equals(beacon.getBlockPos())) {
            remove(level, previousPosition);
        }
        beacon.setPublishedBeaconPosition(beacon.getBlockPos());
        String id = markerId(level, beacon.getBlockPos());
        var data = TradeMapSharedMarkerSavedData.get(level.getServer());
        if (data.removeNavigation(id)) {
            broadcastNavigation(level, new TradeMapNavigationMarkersPacket(List.of(), List.of(id)));
        }
        var marker = marker(level, beacon);
        if (data.upsertPlayerTradePoint(marker)) {
            broadcast(level, new TradeMapTradePointMarkersPacket(List.of(entry(marker)), List.of()));
        }
    }

    public static void suspend(ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        BlockPos position = beacon.publishedBeaconPosition();
        if (position == null) return;
        remove(level, position);
        beacon.setPublishedBeaconPosition(null);
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        String id = markerId(level, pos);
        var data = TradeMapSharedMarkerSavedData.get(level.getServer());
        if (data.removePlayerTradePoint(id)) {
            broadcast(level, new TradeMapTradePointMarkersPacket(List.of(), List.of(id)));
        }
        if (data.removeNavigation(id)) {
            broadcastNavigation(level, new TradeMapNavigationMarkersPacket(List.of(), List.of(id)));
        }
    }

    public static TradeMapTradePointMarkersPacket.Entry entry(
        TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker) {
        UUID owner = marker.ownerId() == null ? new UUID(0L, 0L) : marker.ownerId();
        var type = ResourceLocation.fromNamespaceAndPath("cargoverse", "player_trade_point/" + owner);
        return new TradeMapTradePointMarkersPacket.Entry(marker.markerId(), marker.dimension(), type,
            marker.displayName(), TradeMapTradePointMarkersPacket.PLAYER_TRADE_POINT_LEVEL,
            marker.position(), marker.position().getX(), marker.position().getZ(),
            marker.position().getX(), marker.position().getZ(), marker.consumedCargoGoods(),
            marker.outputCargoGoods(), new TradeMapDiscoveryInfo("", 0L));
    }

    private static TradeMapSharedMarkerSavedData.PlayerTradePointMarker marker(
        ServerLevel level, PlayerTradePointAuxiliaryBlockEntity beacon) {
        String id = markerId(level, beacon.getBlockPos());
        var previous = TradeMapSharedMarkerSavedData.get(level.getServer()).playerTradePoint(id);
        List<String> consumed = previous == null ? List.of() : previous.consumedCargoGoods();
        List<String> output = previous == null ? List.of() : previous.outputCargoGoods();
        var core = beacon.core();
        if (core != null) {
            List<PlayerTradeListing> listings = core.listingSnapshot();
            consumed = listings.stream().filter(PlayerTradeListing::purchasesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
            output = listings.stream().filter(PlayerTradeListing::salesEnabled)
                .map(PlayerTradeListing::cargoGoodId).toList();
        }
        return new TradeMapSharedMarkerSavedData.PlayerTradePointMarker(id,
            level.dimension().location(), beacon.markerName(), beacon.getBlockPos(),
            beacon.ownerId(), true, consumed, output);
    }

    private static void broadcastNavigation(ServerLevel level, TradeMapNavigationMarkersPacket packet) {
        for (var player : level.players()) PacketDistributor.sendToPlayer(player, packet);
    }

    private static void broadcast(ServerLevel level, TradeMapTradePointMarkersPacket packet) {
        for (var player : level.players()) PacketDistributor.sendToPlayer(player, packet);
    }

    private static String markerId(ServerLevel level, BlockPos pos) {
        return "player_trade_point|" + level.dimension().location() + "|"
            + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    private PlayerTradePointBeaconSync() {}
}
