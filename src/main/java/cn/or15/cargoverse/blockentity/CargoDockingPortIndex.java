package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import dev.ryanhcode.sable.sublevel.SubLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class CargoDockingPortIndex {
    private static final long REFRESH_INTERVAL_TICKS = 5L;
    private static final Map<Level, LevelIndex> LEVELS = new WeakHashMap<>();

    private CargoDockingPortIndex() {
    }

    static void register(Level level, BlockPos pos) {
        if (level != null && pos != null) {
            LEVELS.computeIfAbsent(level, ignored -> new LevelIndex()).positions.add(pos.immutable());
        }
    }

    static void unregister(Level level, BlockPos pos) {
        LevelIndex index = level == null ? null : LEVELS.get(level);
        if (index != null && pos != null) {
            index.positions.remove(pos);
            index.lastRefreshGameTime = Long.MIN_VALUE;
        }
    }

    static List<CargoDockingPortBlockEntity> nearby(ServerLevel level,
                                                     CargoDockingPortBlockEntity source,
                                                     double range) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.refresh(level);
        Vec3 center = globalPosition(level, source);
        int chunkRadius = Math.max(1, Mth.ceil(range / 16.0D));
        int centerChunkX = Mth.floor(center.x) >> 4;
        int centerChunkZ = Mth.floor(center.z) >> 4;
        List<CargoDockingPortBlockEntity> result = new ArrayList<>();
        for (int chunkX = centerChunkX - chunkRadius; chunkX <= centerChunkX + chunkRadius; chunkX++) {
            for (int chunkZ = centerChunkZ - chunkRadius; chunkZ <= centerChunkZ + chunkRadius; chunkZ++) {
                for (BlockPos pos : index.byGlobalChunk.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of())) {
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof CargoDockingPortBlockEntity port && port != source) {
                        result.add(port);
                    }
                }
            }
        }
        return result;
    }

    static void clearReferencesTo(ServerLevel level, CargoDockingPortBlockEntity source) {
        LevelIndex index = LEVELS.get(level);
        if (index == null || source == null) {
            return;
        }
        for (BlockPos pos : List.copyOf(index.positions)) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!(blockEntity instanceof CargoDockingPortBlockEntity port) || port == source) {
                continue;
            }
            if (port.referencesPort(source.getBlockPos()) && port.clearLocalPairingState()) {
                port.notifyUpdate();
            }
        }
    }

    static boolean hasDockBetween(ServerLevel level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.refresh(level);
        SubLevel firstSubLevel = first.getLatestSubLevel();
        SubLevel secondSubLevel = second.getLatestSubLevel();
        if (firstSubLevel == null
            || secondSubLevel == null
            || CargoDockingPortBlockEntity.sameSubLevel(firstSubLevel, secondSubLevel)) {
            return false;
        }

        for (BlockPos pos : List.copyOf(index.positions)) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!(blockEntity instanceof CargoDockingPortBlockEntity port) || !port.hasOtherPort()) {
                continue;
            }
            CargoDockingPortBlockEntity other = port.getOtherPort();
            if (other == null) {
                continue;
            }
            SubLevel portSubLevel = port.getLatestSubLevel();
            SubLevel otherSubLevel = other.getLatestSubLevel();
            if ((CargoDockingPortBlockEntity.sameSubLevel(portSubLevel, firstSubLevel)
                && CargoDockingPortBlockEntity.sameSubLevel(otherSubLevel, secondSubLevel))
                || (CargoDockingPortBlockEntity.sameSubLevel(portSubLevel, secondSubLevel)
                && CargoDockingPortBlockEntity.sameSubLevel(otherSubLevel, firstSubLevel))) {
                return true;
            }
        }
        return false;
    }

    static List<CargoDockingPortBlockEntity> all(ServerLevel level) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.refresh(level);
        List<CargoDockingPortBlockEntity> result = new ArrayList<>();
        for (BlockPos pos : List.copyOf(index.positions)) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof CargoDockingPortBlockEntity port) {
                result.add(port);
            }
        }
        return result;
    }

    private static Vec3 globalPosition(ServerLevel level, CargoDockingPortBlockEntity port) {
        return Sable.HELPER.projectOutOfSubLevel(level, port.getDockingSurfacePosition());
    }

    private static final class LevelIndex {
        private final Set<BlockPos> positions = new HashSet<>();
        private final Map<Long, List<BlockPos>> byGlobalChunk = new HashMap<>();
        private long lastRefreshGameTime = Long.MIN_VALUE;

        private void refresh(ServerLevel level) {
            long gameTime = level.getGameTime();
            if (lastRefreshGameTime != Long.MIN_VALUE && gameTime - lastRefreshGameTime < REFRESH_INTERVAL_TICKS) {
                return;
            }
            lastRefreshGameTime = gameTime;
            byGlobalChunk.clear();
            Iterator<BlockPos> iterator = positions.iterator();
            while (iterator.hasNext()) {
                BlockPos pos = iterator.next();
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (!(blockEntity instanceof CargoDockingPortBlockEntity port)) {
                    iterator.remove();
                    continue;
                }
                Vec3 global = globalPosition(level, port);
                long chunkKey = ChunkPos.asLong(Mth.floor(global.x) >> 4, Mth.floor(global.z) >> 4);
                byGlobalChunk.computeIfAbsent(chunkKey, ignored -> new ArrayList<>()).add(pos);
            }
        }
    }
}
