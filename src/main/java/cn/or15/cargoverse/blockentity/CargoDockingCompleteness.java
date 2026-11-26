package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.registry.ModBlocks;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.HashSet;
import java.util.Set;

/** Full structure inventory; deliberately independent of nearby-port index registration order. */
final class CargoDockingCompleteness {
    private CargoDockingCompleteness() {}

    /** Counts the whole group, including members that are outside the current matching tolerance. */
    static boolean hasEnoughConnectors(CargoDockingPortBlockEntity main, CargoDockingPortBlockEntity passive) {
        if (main == null || passive == null || main.getLevel() != passive.getLevel()) return false;
        SubLevel source = main.getLatestSubLevel(), target = passive.getLatestSubLevel();
        if (source == null || target == null) return false;
        int required = 0;
        for (var holder : target.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                if (chunk.getBlockState(pos).is(ModBlocks.CARGO_DOCKING_PORT.get())) required++;
            }
        }
        if (required == 0) return false;
        int available = 0;
        for (var holder : source.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                if (chunk.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity connector
                    && !connector.isRemoved() && connector.isActiveConnector()
                    && connector.getDockingFrequency() == main.getDockingFrequency()
                    && ++available >= required) return true;
            }
        }
        return false;
    }

    static CargoDockingSupportSnapshot prepare(ServerLevel level, CargoDockingPortBlockEntity main,
                                               CargoDockingPortBlockEntity passive) {
        CargoDockingSupportSnapshot snapshot = match(level, main, passive);
        return isComplete(passive, snapshot) ? snapshot : null;
    }

    static CargoDockingSupportSnapshot match(ServerLevel level, CargoDockingPortBlockEntity main,
                                             CargoDockingPortBlockEntity passive) {
        if (main == null || passive == null || main.getLatestSubLevel() == null
            || passive.getLatestSubLevel() == null) return null;
        registerConnectors(level, main.getLatestSubLevel());
        registerConnectors(level, passive.getLatestSubLevel());
        return CargoDockingSupportValidator.validate(level,
            CargoDockingGroupKey.from(main), passive.getLatestSubLevel().getUniqueId(),
            main.getBlockPos(), passive.getBlockPos(), null);
    }

    static boolean isComplete(CargoDockingPortBlockEntity passive, CargoDockingSupportSnapshot snapshot) {
        if (passive == null || snapshot == null || passive.getLatestSubLevel() == null) return false;
        Set<BlockPos> required = new HashSet<>();
        for (var holder : passive.getLatestSubLevel().getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                if (chunk.getBlockState(pos).is(ModBlocks.CARGO_DOCKING_PORT.get())) required.add(pos.immutable());
            }
        }
        return coversAll(snapshot, required);
    }

    static boolean coversAll(CargoDockingSupportSnapshot snapshot, Set<BlockPos> required) {
        return snapshot != null && !required.isEmpty()
            && snapshot.validConnectorCount() == required.size()
            && snapshot.allPassivePorts().equals(required);
    }

    private static void registerConnectors(ServerLevel level, SubLevel structure) {
        for (var holder : structure.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (BlockPos pos : chunk.getBlockEntitiesPos()) {
                if (chunk.getBlockEntity(pos) instanceof CargoDockingPortBlockEntity port
                    && (port.isActiveConnector() || port.isPassivePort())) CargoDockingPortIndex.register(level, port);
            }
        }
    }
}
