package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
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
        Set<RotaryDockingEndpointIdentity> candidates = new HashSet<>();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                candidates.addAll(index.byGlobalChunk.getOrDefault(ChunkPos.asLong(x, z), Set.of()));
            }
        }
        return index.resolve(level, candidates);
    }

    static boolean reserve(ServerLevel level, RotaryDockingEndpointIdentity point,
                           BlockPos interfacePos) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        BlockPos existing = index.interfaceByPoint.putIfAbsent(point, interfacePos.immutable());
        return existing == null || existing.equals(interfacePos);
    }

    static void release(ServerLevel level, RotaryDockingEndpointIdentity point,
                        BlockPos interfacePos) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return;
        index.interfaceByPoint.remove(point, interfacePos);
        removeIfEmpty(level, index);
    }

    static boolean isReserved(ServerLevel level, RotaryDockingEndpointIdentity point) {
        LevelIndex index = LEVELS.get(level);
        return index != null && index.interfaceByPoint.containsKey(point);
    }

    static void pointRemoved(ServerLevel level, HeavyConnectionPointBlockEntity point) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return;
        RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(point);
        if (identity == null) return;
        boolean stillPresent = level.getBlockState(point.getBlockPos())
            .is(cn.or15.cargoverse.registry.ModBlocks.HEAVY_CONNECTION_POINT.get());
        invalidate(level, index, identity, stillPresent);
    }

    private static void removeIfEmpty(ServerLevel level, LevelIndex index) {
        if (index.positions.isEmpty() && index.interfaceByPoint.isEmpty()) LEVELS.remove(level);
    }

    private static final class LevelIndex {
        private final Map<RotaryDockingEndpointIdentity, BlockPos> positions = new HashMap<>();
        private final Map<Long, Set<RotaryDockingEndpointIdentity>> byGlobalChunk = new HashMap<>();
        private final Map<RotaryDockingEndpointIdentity, Long> globalChunkByPosition = new HashMap<>();
        private final Map<RotaryDockingEndpointIdentity, BlockPos> interfaceByPoint = new HashMap<>();

        void update(ServerLevel level, HeavyConnectionPointBlockEntity point) {
            RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(point);
            if (identity == null) return;
            BlockPos pos = point.getBlockPos().immutable();
            this.positions.put(identity, pos);
            Vec3 global = Sable.HELPER.projectOutOfSubLevel(level,
                Vec3.atCenterOf(point.dockingBlockPos()));
            long chunk = ChunkPos.asLong(Mth.floor(global.x) >> 4, Mth.floor(global.z) >> 4);
            Long previous = this.globalChunkByPosition.put(identity, chunk);
            if (previous != null && previous != chunk) removeFrom(this.byGlobalChunk, previous, identity);
            this.byGlobalChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(identity);
        }

        List<HeavyConnectionPointBlockEntity> resolve(ServerLevel level,
                                                       Iterable<RotaryDockingEndpointIdentity> identities) {
            List<HeavyConnectionPointBlockEntity> result = new ArrayList<>();
            List<RotaryDockingEndpointIdentity> stale = new ArrayList<>();
            for (RotaryDockingEndpointIdentity identity : identities) {
                RotaryDockingEndpointIdentity.Resolution resolution = identity.resolve(level);
                if (resolution.status() == RotaryDockingEndpointIdentity.Status.FOUND) {
                    result.add(resolution.point());
                } else if (resolution.status() == RotaryDockingEndpointIdentity.Status.INVALID) {
                    stale.add(identity);
                }
            }
            stale.forEach(identity -> invalidate(level, this, identity, false));
            return result;
        }

        void remove(RotaryDockingEndpointIdentity identity) {
            this.positions.remove(identity);
            Long chunk = this.globalChunkByPosition.remove(identity);
            if (chunk != null) removeFrom(this.byGlobalChunk, chunk, identity);
        }

        private static <K, V> void removeFrom(Map<K, Set<V>> index, K key, V value) {
            Set<V> members = index.get(key);
            if (members == null) return;
            members.remove(value);
            if (members.isEmpty()) index.remove(key);
        }
    }

    private static void invalidate(ServerLevel level, LevelIndex index,
                                   RotaryDockingEndpointIdentity identity,
                                   boolean retryable) {
        BlockPos active = index.interfaceByPoint.remove(identity);
        index.remove(identity);
        if (active != null
            && level.getBlockEntity(active) instanceof RotaryDockingConnectorBlockEntity connector) {
            connector.onPassivePortUnavailable(identity, retryable);
        }
        removeIfEmpty(level, index);
    }
}
