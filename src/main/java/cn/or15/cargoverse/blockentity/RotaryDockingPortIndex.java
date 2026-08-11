package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Spatial and occupancy index owned exclusively by the heavy docking system. */
final class RotaryDockingPortIndex {
    private static final Map<ServerLevel, LevelIndex> LEVELS = new WeakHashMap<>();

    private RotaryDockingPortIndex() {
    }

    static void register(ServerLevel level, HeavyConnectionPointBlockEntity point) {
        LEVELS.computeIfAbsent(level, ignored -> new LevelIndex()).update(level, point);
    }

    static List<HeavyConnectionPointBlockEntity> nearby(ServerLevel level,
                                                         DockingEndpoint source,
                                                         double range) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level,
            Vec3.atCenterOf(source.dockingBlockPos()));
        int radius = Math.max(1, Mth.ceil(range / 16.0D));
        int centerX = Mth.floor(center.x) >> 4;
        int centerZ = Mth.floor(center.z) >> 4;
        Set<BlockPos> candidates = new HashSet<>();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                candidates.addAll(index.byGlobalChunk.getOrDefault(ChunkPos.asLong(x, z), Set.of()));
            }
        }
        return index.resolve(level, candidates);
    }

    static boolean reserve(ServerLevel level, BlockPos point, BlockPos interfacePos) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        BlockPos existing = index.interfaceByPoint.putIfAbsent(point.immutable(), interfacePos.immutable());
        return existing == null || existing.equals(interfacePos);
    }

    static void release(ServerLevel level, BlockPos point, BlockPos interfacePos) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return;
        index.interfaceByPoint.remove(point, interfacePos);
        removeIfEmpty(level, index);
    }

    static boolean isReserved(ServerLevel level, BlockPos point) {
        LevelIndex index = LEVELS.get(level);
        return index != null && index.interfaceByPoint.containsKey(point);
    }

    static void pointRemoved(ServerLevel level, BlockPos point) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return;
        BlockPos active = index.interfaceByPoint.remove(point);
        index.remove(point);
        if (active != null
            && level.getBlockEntity(active) instanceof RotaryDockingConnectorBlockEntity connector) {
            connector.onPassivePortLost(point);
        }
        removeIfEmpty(level, index);
    }

    private static void removeIfEmpty(ServerLevel level, LevelIndex index) {
        if (index.positions.isEmpty() && index.interfaceByPoint.isEmpty()) LEVELS.remove(level);
    }

    private static final class LevelIndex {
        private final Set<BlockPos> positions = new HashSet<>();
        private final Map<Long, Set<BlockPos>> byGlobalChunk = new HashMap<>();
        private final Map<BlockPos, Long> globalChunkByPosition = new HashMap<>();
        private final Map<BlockPos, BlockPos> interfaceByPoint = new HashMap<>();

        void update(ServerLevel level, HeavyConnectionPointBlockEntity point) {
            BlockPos pos = point.getBlockPos().immutable();
            this.positions.add(pos);
            Vec3 global = Sable.HELPER.projectOutOfSubLevel(level,
                Vec3.atCenterOf(point.dockingBlockPos()));
            long chunk = ChunkPos.asLong(Mth.floor(global.x) >> 4, Mth.floor(global.z) >> 4);
            Long previous = this.globalChunkByPosition.put(pos, chunk);
            if (previous != null && previous != chunk) removeFrom(this.byGlobalChunk, previous, pos);
            this.byGlobalChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(pos);
        }

        List<HeavyConnectionPointBlockEntity> resolve(ServerLevel level, Iterable<BlockPos> positions) {
            List<HeavyConnectionPointBlockEntity> result = new ArrayList<>();
            List<BlockPos> stale = new ArrayList<>();
            for (BlockPos pos : positions) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof HeavyConnectionPointBlockEntity point) result.add(point);
                else stale.add(pos);
            }
            stale.forEach(this::remove);
            return result;
        }

        void remove(BlockPos pos) {
            this.positions.remove(pos);
            Long chunk = this.globalChunkByPosition.remove(pos);
            if (chunk != null) removeFrom(this.byGlobalChunk, chunk, pos);
        }

        private static <K> void removeFrom(Map<K, Set<BlockPos>> index, K key, BlockPos pos) {
            Set<BlockPos> members = index.get(key);
            if (members == null) return;
            members.remove(pos);
            if (members.isEmpty()) index.remove(key);
        }
    }
}
