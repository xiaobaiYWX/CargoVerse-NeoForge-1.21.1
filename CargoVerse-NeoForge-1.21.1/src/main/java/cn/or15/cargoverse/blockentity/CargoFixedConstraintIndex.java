package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Direct adjacency index for CargoVerse-owned fixed constraints.
 *
 * <p>This is intentionally not a constraint graph. A query for A returns only
 * bodies directly joined to A; callers must not recursively query the returned
 * bodies. That keeps active rail-slider maintenance proportional to the number
 * of attachments on that slider instead of to every CargoVerse constraint.</p>
 */
final class CargoFixedConstraintIndex {
    private static final Map<ServerLevel, LevelIndex> LEVELS = new WeakHashMap<>();

    private CargoFixedConstraintIndex() {
    }

    static void register(ServerLevel level, FixedConstraintHandle handle,
                         ServerSubLevel first, ServerSubLevel second) {
        if (level == null || handle == null || first == null || second == null) return;
        UUID firstId = first.getUniqueId();
        UUID secondId = second.getUniqueId();
        if (firstId == null || secondId == null || firstId.equals(secondId)) return;
        synchronized (LEVELS) {
            LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
            if (index.byHandle.containsKey(handle)) return;
            index.byHandle.put(handle, new Relation(firstId, secondId));
            index.add(firstId, secondId, second, handle);
            index.add(secondId, firstId, first, handle);
        }
    }

    static void unregister(ServerLevel level, FixedConstraintHandle handle) {
        if (level == null || handle == null) return;
        synchronized (LEVELS) {
            LevelIndex index = LEVELS.get(level);
            if (index == null) return;
            index.removeHandle(handle);
            if (index.byHandle.isEmpty()) LEVELS.remove(level);
        }
    }

    /** Returns a snapshot of A's direct neighbors only. */
    static List<ServerSubLevel> directNeighbors(ServerLevel level, UUID rootId) {
        if (level == null || rootId == null) return List.of();
        synchronized (LEVELS) {
            LevelIndex index = LEVELS.get(level);
            if (index == null) return List.of();
            Map<UUID, Neighbor> neighbors = index.adjacency.get(rootId);
            if (neighbors == null || neighbors.isEmpty()) return List.of();

            // Constraint owners normally unregister explicitly. Unloads and external
            // physics cleanup can invalidate a handle first, so prune only handles
            // adjacent to this active slider. This keeps the hot path O(local degree)
            // and avoids retaining unloaded SubLevels without a global constraint scan.
            List<FixedConstraintHandle> invalid = new ArrayList<>();
            for (Neighbor neighbor : neighbors.values()) {
                for (FixedConstraintHandle handle : neighbor.handles.keySet()) {
                    if (!handle.isValid()) invalid.add(handle);
                }
            }
            for (FixedConstraintHandle handle : invalid) index.removeHandle(handle);

            neighbors = index.adjacency.get(rootId);
            if (neighbors == null || neighbors.isEmpty()) {
                if (index.byHandle.isEmpty()) LEVELS.remove(level);
                return List.of();
            }
            List<ServerSubLevel> result = new ArrayList<>(neighbors.size());
            for (Neighbor neighbor : neighbors.values()) {
                if (neighbor.body != null && !neighbor.body.isRemoved()) result.add(neighbor.body);
            }
            return List.copyOf(result);
        }
    }

    private record Relation(UUID first, UUID second) {
    }

    private static final class Neighbor {
        ServerSubLevel body;
        final IdentityHashMap<FixedConstraintHandle, Boolean> handles = new IdentityHashMap<>();

        Neighbor(ServerSubLevel body, FixedConstraintHandle handle) {
            this.body = body;
            this.handles.put(handle, Boolean.TRUE);
        }
    }

    private static final class LevelIndex {
        final IdentityHashMap<FixedConstraintHandle, Relation> byHandle = new IdentityHashMap<>();
        final Map<UUID, Map<UUID, Neighbor>> adjacency = new LinkedHashMap<>();

        void add(UUID root, UUID neighborId, ServerSubLevel body, FixedConstraintHandle handle) {
            Map<UUID, Neighbor> neighbors = this.adjacency.computeIfAbsent(root,
                ignored -> new LinkedHashMap<>());
            Neighbor neighbor = neighbors.get(neighborId);
            if (neighbor == null) {
                neighbors.put(neighborId, new Neighbor(body, handle));
            } else {
                neighbor.body = body;
                neighbor.handles.put(handle, Boolean.TRUE);
            }
        }

        void removeHandle(FixedConstraintHandle handle) {
            Relation relation = this.byHandle.remove(handle);
            if (relation == null) return;
            this.remove(relation.first, relation.second, handle);
            this.remove(relation.second, relation.first, handle);
        }

        void remove(UUID root, UUID neighborId, FixedConstraintHandle handle) {
            Map<UUID, Neighbor> neighbors = this.adjacency.get(root);
            if (neighbors == null) return;
            Neighbor neighbor = neighbors.get(neighborId);
            if (neighbor == null) return;
            neighbor.handles.remove(handle);
            if (neighbor.handles.isEmpty()) neighbors.remove(neighborId);
            if (neighbors.isEmpty()) this.adjacency.remove(root);
        }
    }
}
