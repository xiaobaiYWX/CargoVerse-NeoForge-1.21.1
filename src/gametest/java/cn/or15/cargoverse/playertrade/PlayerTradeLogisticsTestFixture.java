package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/** World-test fixture: real horizontal tunnel paths; no remote-binding authority bypass. */
public final class PlayerTradeLogisticsTestFixture {
    /** Previous batches share a server, but must not retain background rebuilds in a budget probe. */
    public static void pauseExistingNetworks(ServerLevel level) {
        var data = PlayerTradePointSavedData.get(level);
        for (var dimension : level.getServer().getAllLevels()) {
            for (var entry : data.entries()) {
                var core = data.resolve(dimension, entry.id());
                if (core != null) core.pauseTrading();
            }
        }
    }

    public static boolean connect(BlockEntity entity, PlayerTradePointBlockEntity core) {
        if (!(entity instanceof PlayerTradePointBoundComponent component) || !(entity.getLevel() instanceof ServerLevel level)
            || !core.isAvailable() || entity.isRemoved()) return false;
        PlayerTradeLogisticsNetwork.get(level).tick(level);
        if (core.isBoundComponent(component.componentType(), entity.getBlockPos())) return true;
        if (entity instanceof PlayerTradeVaultReceiverBlockEntity receiver && !receiver.bindingRejection(core).isEmpty()) return false;
        var ports = new java.util.LinkedHashSet<BlockPos>();
        for (var member : BlockPos.betweenClosed(entity.getBlockPos().offset(-2, 0, -2), entity.getBlockPos().offset(2, 5, 2))) {
            if (PlayerTradeLogisticsEndpoints.resolve(level, member) != entity) continue;
            for (var direction : Direction.Plane.HORIZONTAL) {
                if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member), direction)) continue;
                var port = member.relative(direction);
                if (level.getBlockState(port).isAir() || level.getBlockState(port).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())) ports.add(port.immutable());
            }
        }
        record Step(BlockPos pos, int distance, int estimate) {}
        var queue = new java.util.PriorityQueue<Step>(java.util.Comparator.comparingInt(Step::estimate).thenComparingInt(Step::distance));
        var previous = new java.util.HashMap<BlockPos, BlockPos>();
        var distance = new java.util.HashMap<BlockPos, Integer>();
        for (var member : PlayerTradeLogisticsEndpoints.coreMembers(core.getBlockPos(), core.getBlockState()))
            for (var direction : Direction.Plane.HORIZONTAL) {
                if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member), direction)) continue;
                var pos = member.relative(direction);
                if (allowed(level, pos, core, entity)) { distance.put(pos, 1); queue.add(new Step(pos, 1, 1 + heuristic(pos, ports))); }
            }
        while (!queue.isEmpty() && distance.size() < 100000) {
            var step = queue.remove();
            if (step.distance > cn.or15.cargoverse.config.CargoVerseConfig.playerTradeLogisticsRange.get()) continue;
            if (ports.contains(step.pos)) {
                for (BlockPos pos = step.pos; pos != null; pos = previous.get(pos))
                    if (level.getBlockState(pos).isAir()) level.setBlock(pos, ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
                if (!core.enableTrading()) return false;
                PlayerTradeLogisticsNetwork.get(level).changed(level, core.getBlockPos());
                PlayerTradeLogisticsNetwork.get(level).tick(level);
                return core.isBoundComponent(component.componentType(), entity.getBlockPos());
            }
            for (var direction : Direction.Plane.HORIZONTAL) {
                var pos = step.pos.relative(direction); int next = step.distance + 1;
                if (distance.getOrDefault(pos, Integer.MAX_VALUE) <= next || !allowed(level, pos, core, entity)) continue;
                distance.put(pos, next); previous.put(pos, step.pos); queue.add(new Step(pos, next, next + heuristic(pos, ports)));
            }
        }
        return false;
    }
    private static int heuristic(BlockPos pos, java.util.Set<BlockPos> goals) {
        return goals.stream().mapToInt(goal -> pos.distManhattan(goal)).min().orElse(10000);
    }
    private static boolean allowed(ServerLevel level, BlockPos pos, PlayerTradePointBlockEntity core, BlockEntity target) {
        if (!PlayerTradeLogisticsEndpoints.loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos)) return false;
        var state = level.getBlockState(pos);
        if (!state.isAir() && !state.is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())) return false;
        // Split/merge regressions later fill these gaps with native storage; do not route through the future bridge.
        if (level.getBlockState(pos.above()).is(com.simibubi.create.AllBlocks.FLUID_TANK.get())
            && level.getBlockState(pos.below()).is(com.simibubi.create.AllBlocks.FLUID_TANK.get())) return false;
        if (level.getBlockState(pos.east()).is(com.simibubi.create.AllBlocks.ITEM_VAULT.get())
            && level.getBlockState(pos.west()).is(com.simibubi.create.AllBlocks.ITEM_VAULT.get())) return false;
        if (level.getBlockState(pos.north()).is(com.simibubi.create.AllBlocks.ITEM_VAULT.get())
            && level.getBlockState(pos.south()).is(com.simibubi.create.AllBlocks.ITEM_VAULT.get())) return false;
        var network = PlayerTradeLogisticsNetwork.get(level);
        var owner = network.ownerAt(pos);
        if (owner != null && !owner.equals(core.tradePointId())) return false;
        for (var direction : Direction.Plane.HORIZONTAL) {
            var neighbor = pos.relative(direction); owner = network.ownerAt(neighbor);
            if (owner != null && !owner.equals(core.tradePointId())) return false;
            var entity = PlayerTradeLogisticsEndpoints.resolve(level, neighbor);
            if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(neighbor), direction.getOpposite())) continue;
            if (entity instanceof PlayerTradePointBlockEntity other && other != core) return false;
            // Separate endpoint leaves: do not incidentally claim unrequested stores, or use a
            // previous receiver's removable access stub as a trunk for another receiver.
            if (entity instanceof PlayerTradePointBoundComponent && entity != target) return false;
        }
        return true;
    }
    public static void disconnect(BlockEntity entity) {
        var level = (ServerLevel)entity.getLevel();
        for (var member : BlockPos.betweenClosed(entity.getBlockPos().offset(-2, 0, -2), entity.getBlockPos().offset(2, 5, 2))) {
            if (PlayerTradeLogisticsEndpoints.resolve(level, member) != entity) continue;
            for (var direction : Direction.Plane.HORIZONTAL) {
                if (!PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member), direction)) continue;
                var pos = member.relative(direction);
                if (level.getBlockState(pos).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())) level.removeBlock(pos, false);
            }
        }
        PlayerTradeLogisticsNetwork.get(level).tick(level);
    }
    private PlayerTradeLogisticsTestFixture() {}
}
