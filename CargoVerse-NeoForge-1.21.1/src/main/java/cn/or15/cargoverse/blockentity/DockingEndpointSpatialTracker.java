package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Incremental chunk buckets for endpoints attached to moving structures.
 * Structure transforms are sampled once per refresh and shared by every endpoint on that structure.
 */
final class DockingEndpointSpatialTracker<K> {
    private final Map<K, Entry> entries = new HashMap<>();
    private final Map<Long, Set<K>> byGlobalChunk = new HashMap<>();
    private final Map<UUID, StructureBucket<K>> endpointsByStructure = new HashMap<>();
    private final ArrayDeque<UUID> movementQueue = new ArrayDeque<>();
    private final Set<UUID> queuedStructures = new HashSet<>();
    private final Map<UUID, Long> fullyRefreshedAtTick = new HashMap<>();
    private final Map<UUID, CachedTransform> transformByStructure = new HashMap<>();
    private long lastBudgetTick = Long.MIN_VALUE;

    void register(K key, UUID structureId, Vec3 localPosition, Vec3 globalPosition) {
        Entry previous = this.entries.get(key);
        if (previous != null && (!equals(previous.structureId, structureId)
            || !previous.localPosition.equals(localPosition))) {
            this.removeStructureMember(previous.structureId, key);
        }
        Entry next = new Entry(structureId, localPosition,
            globalPosition, chunkAt(globalPosition));
        this.entries.put(key, next);
        this.addStructureMember(structureId, key);
        if (previous == null || previous.globalChunk != next.globalChunk) {
            if (previous != null) removeFrom(this.byGlobalChunk, previous.globalChunk, key);
            this.byGlobalChunk.computeIfAbsent(next.globalChunk, ignored -> new HashSet<>()).add(key);
        }
    }

    void unregister(K key) {
        Entry removed = this.entries.remove(key);
        if (removed == null) return;
        removeFrom(this.byGlobalChunk, removed.globalChunk, key);
        this.removeStructureMember(removed.structureId, key);
    }

    Set<K> inChunk(long chunk) {
        return this.byGlobalChunk.getOrDefault(chunk, Set.of());
    }

    Vec3 globalPosition(K key) {
        Entry entry = this.entries.get(key);
        return entry == null ? null : entry.globalPosition;
    }

    boolean matches(K key, UUID structureId, Vec3 localPosition) {
        Entry entry = this.entries.get(key);
        return entry != null && equals(entry.structureId, structureId)
            && entry.localPosition.equals(localPosition);
    }

    private UUID structureId(K key) {
        Entry entry = this.entries.get(key);
        return entry == null ? null : entry.structureId;
    }

    static StructureTransform sableTransform(ServerLevel level, UUID structureId) {
        SubLevel subLevel = SubLevelContainer.getContainer(level).getSubLevel(structureId);
        if (subLevel == null) return null;
        var pose = subLevel.logicalPose();
        Vector3d local = new Vector3d();
        Vector3d global = new Vector3d();
        return position -> {
            pose.transformPosition(local.set(position.x, position.y, position.z), global);
            return new Vec3(global.x, global.y, global.z);
        };
    }

    void refreshBudget(long gameTime, int endpointBudget, TransformResolver resolver) {
        if (this.lastBudgetTick == gameTime) return;
        this.lastBudgetTick = gameTime;
        int remaining = Math.max(1, endpointBudget);
        int structuresToVisit = this.movementQueue.size();
        while (remaining > 0 && structuresToVisit-- > 0) {
            UUID structureId = this.movementQueue.pollFirst();
            if (structureId == null) return;
            StructureBucket<K> bucket = this.endpointsByStructure.get(structureId);
            if (bucket == null || bucket.members.isEmpty()) {
                this.queuedStructures.remove(structureId);
                this.fullyRefreshedAtTick.remove(structureId);
                this.transformByStructure.remove(structureId);
                continue;
            }
            this.movementQueue.addLast(structureId);
            if (this.fullyRefreshedAtTick.getOrDefault(structureId, Long.MIN_VALUE) == gameTime) {
                continue;
            }
            StructureTransform transform = this.transformFor(structureId, gameTime, resolver);
            if (transform == null) {
                remaining--;
                continue;
            }
            int processed = Math.min(remaining, bucket.pending.size());
            for (int index = 0; index < processed; index++) {
                K endpoint = bucket.pending.removeFirst();
                this.refreshEndpoint(structureId, endpoint, transform);
                bucket.pending.addLast(endpoint);
            }
            if (processed == bucket.members.size()) {
                this.fullyRefreshedAtTick.put(structureId, gameTime);
            }
            remaining -= Math.max(1, processed);
        }
    }

    void refreshStructure(K endpoint, long gameTime, TransformResolver resolver) {
        UUID structureId = this.structureId(endpoint);
        if (structureId == null) return;
        StructureTransform transform = this.transformFor(structureId, gameTime, resolver);
        if (transform == null) return;
        this.refreshEndpoint(structureId, endpoint, transform);
    }

    private void refreshEndpoint(UUID structureId, K endpoint, StructureTransform transform) {
        Entry previous = this.entries.get(endpoint);
        if (previous == null || !structureId.equals(previous.structureId)) return;
        Vec3 global = transform.project(previous.localPosition);
        long nextChunk = chunkAt(global);
        if (nextChunk != previous.globalChunk) {
            removeFrom(this.byGlobalChunk, previous.globalChunk, endpoint);
            this.byGlobalChunk.computeIfAbsent(nextChunk, ignored -> new HashSet<>()).add(endpoint);
        }
        previous.globalPosition = global;
        previous.globalChunk = nextChunk;
    }

    private StructureTransform transformFor(UUID structureId, long gameTime,
                                            TransformResolver resolver) {
        CachedTransform cached = this.transformByStructure.get(structureId);
        if (cached != null && cached.gameTime == gameTime) return cached.transform;
        StructureTransform transform = resolver.resolve(structureId);
        if (transform != null) {
            this.transformByStructure.put(structureId, new CachedTransform(gameTime, transform));
        }
        return transform;
    }

    private void addStructureMember(UUID structureId, K endpoint) {
        if (structureId == null) return;
        this.endpointsByStructure.computeIfAbsent(structureId,
            ignored -> new StructureBucket<>()).add(endpoint);
        if (this.queuedStructures.add(structureId)) this.movementQueue.addLast(structureId);
    }

    private void removeStructureMember(UUID structureId, K endpoint) {
        if (structureId == null) return;
        StructureBucket<K> bucket = this.endpointsByStructure.get(structureId);
        if (bucket == null) return;
        bucket.remove(endpoint);
        if (!bucket.members.isEmpty()) return;
        this.endpointsByStructure.remove(structureId);
        this.queuedStructures.remove(structureId);
        this.movementQueue.remove(structureId);
        this.fullyRefreshedAtTick.remove(structureId);
        this.transformByStructure.remove(structureId);
    }

    private static boolean equals(Object first, Object second) {
        return first == null ? second == null : first.equals(second);
    }

    private static long chunkAt(Vec3 position) {
        return ChunkPos.asLong(Mth.floor(position.x) >> 4, Mth.floor(position.z) >> 4);
    }

    private static <K, V> void removeFrom(Map<K, Set<V>> index, K key, V value) {
        Set<V> members = index.get(key);
        if (members == null) return;
        members.remove(value);
        if (members.isEmpty()) index.remove(key);
    }

    @FunctionalInterface
    interface TransformResolver {
        StructureTransform resolve(UUID structureId);
    }

    @FunctionalInterface
    interface StructureTransform {
        Vec3 project(Vec3 localPosition);
    }

    private static final class Entry {
        private final UUID structureId;
        private final Vec3 localPosition;
        private Vec3 globalPosition;
        private long globalChunk;

        private Entry(UUID structureId, Vec3 localPosition,
                      Vec3 globalPosition, long globalChunk) {
            this.structureId = structureId;
            this.localPosition = localPosition;
            this.globalPosition = globalPosition;
            this.globalChunk = globalChunk;
        }
    }

    private static final class StructureBucket<K> {
        private final Set<K> members = new LinkedHashSet<>();
        private final ArrayDeque<K> pending = new ArrayDeque<>();

        private void add(K endpoint) {
            if (this.members.add(endpoint)) this.pending.addLast(endpoint);
        }

        private void remove(K endpoint) {
            if (!this.members.remove(endpoint)) return;
            this.pending.remove(endpoint);
        }
    }

    private record CachedTransform(long gameTime, StructureTransform transform) {
    }
}
