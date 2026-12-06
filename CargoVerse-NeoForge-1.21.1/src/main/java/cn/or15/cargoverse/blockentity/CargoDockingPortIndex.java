package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Incremental spatial, group-membership, and physical-pair index for docking ports. */
final class CargoDockingPortIndex {
    private static final int MOVEMENT_REFRESH_BUDGET = 256;
    private static final Map<Level, LevelIndex> LEVELS = new WeakHashMap<>();

    private CargoDockingPortIndex() {
    }

    static boolean register(ServerLevel level, CargoDockingPortBlockEntity port) {
        if (level == null || port == null || structureId(port) == null) return false;
        LEVELS.computeIfAbsent(level, ignored -> new LevelIndex()).register(level, port);
        return true;
    }

    static void update(ServerLevel level, CargoDockingPortBlockEntity port) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.registerIfAbsent(level, port);
        index.updateGroup(port);
    }

    static void unregister(Level level, BlockPos pos) {
        LevelIndex index = level == null ? null : LEVELS.get(level);
        if (index != null && pos != null) index.remove(pos);
    }

    static CargoDockingGroupKey previousGroupKey(ServerLevel level, BlockPos pos) {
        LevelIndex index = LEVELS.get(level);
        return index == null ? null : index.groupByPosition.get(pos);
    }

    static List<CargoDockingPortBlockEntity> members(ServerLevel level, CargoDockingGroupKey key) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return List.of();
        return index.resolve(level, index.byGroup.getOrDefault(key, Set.of()));
    }

    static List<CargoDockingPortBlockEntity> nearby(ServerLevel level,
                                                     CargoDockingPortBlockEntity source,
                                                     double range) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.registerIfAbsent(level, source);
        index.spatial.refreshBudget(level.getGameTime(), MOVEMENT_REFRESH_BUDGET,
            structureId -> DockingEndpointSpatialTracker.sableTransform(level, structureId));
        BlockPos sourcePos = source.getBlockPos();
        index.spatial.refreshStructure(sourcePos, level.getGameTime(),
            structureId -> DockingEndpointSpatialTracker.sableTransform(level, structureId));
        Vec3 center = index.spatial.globalPosition(sourcePos);
        if (center == null) center = globalPosition(level, source);
        int radius = Math.max(1, Mth.ceil(range / 16.0D));
        int centerX = Mth.floor(center.x) >> 4;
        int centerZ = Mth.floor(center.z) >> 4;
        Set<BlockPos> candidates = new HashSet<>();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                candidates.addAll(index.spatial.inChunk(ChunkPos.asLong(x, z)));
            }
        }
        List<CargoDockingPortBlockEntity> result = index.resolve(level, candidates);
        result.remove(source);
        return result;
    }

    static void recordPair(ServerLevel level, CargoDockingPortBlockEntity first,
                           CargoDockingPortBlockEntity second) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        index.recordPeer(first.getBlockPos(), second.getBlockPos());
        index.recordPeer(second.getBlockPos(), first.getBlockPos());
        StructurePair structures = StructurePair.of(structureId(first), structureId(second));
        if (structures != null) {
            Set<BlockPos> members = index.docksByStructures
                .computeIfAbsent(structures, ignored -> new HashSet<>());
            BlockPos firstPos = first.getBlockPos().immutable();
            BlockPos secondPos = second.getBlockPos().immutable();
            members.add(firstPos);
            members.add(secondPos);
            index.structurePairByPort.put(firstPos, structures);
            index.structurePairByPort.put(secondPos, structures);
        }
    }

    static void clearPair(ServerLevel level, BlockPos portPos) {
        LevelIndex index = LEVELS.get(level);
        if (index != null) index.clearPeer(portPos);
    }

    static void recordOwningGroup(ServerLevel level, BlockPos passivePortPos,
                                  CargoDockingGroupKey groupKey) {
        if (level == null || passivePortPos == null || groupKey == null) return;
        LEVELS.computeIfAbsent(level, ignored -> new LevelIndex())
            .recordOwningGroup(passivePortPos, groupKey);
    }

    static CargoDockingGroupKey owningGroup(ServerLevel level, BlockPos passivePortPos) {
        LevelIndex index = LEVELS.get(level);
        return index == null ? null : index.owningGroup(passivePortPos);
    }

    static CargoDockingGroupKey supportOwner(ServerLevel level, BlockPos passivePortPos) {
        LevelIndex index = LEVELS.get(level);
        return index == null ? null : index.supportOwner(passivePortPos);
    }

    static void recordSupportOwner(ServerLevel level, BlockPos passivePortPos,
                                   CargoDockingGroupKey groupKey) {
        if (level == null || passivePortPos == null || groupKey == null) return;
        LEVELS.computeIfAbsent(level, ignored -> new LevelIndex())
            .recordSupportOwner(passivePortPos, groupKey);
    }

    static void clearSupportOwner(ServerLevel level, BlockPos passivePortPos,
                                  CargoDockingGroupKey expectedGroup) {
        LevelIndex index = LEVELS.get(level);
        if (index != null) index.clearSupportOwner(passivePortPos, expectedGroup);
    }

    static void clearOwningGroup(ServerLevel level, BlockPos passivePortPos,
                                 CargoDockingGroupKey expectedGroup) {
        LevelIndex index = LEVELS.get(level);
        if (index != null) index.clearOwningGroup(passivePortPos, expectedGroup);
    }

    static void clearReferencesTo(ServerLevel level, CargoDockingPortBlockEntity source) {
        LevelIndex index = LEVELS.get(level);
        if (index == null || source == null) return;
        Set<BlockPos> affected = new HashSet<>(
            index.referencesByTarget.getOrDefault(source.getBlockPos(), Set.of()));
        BlockPos directPeer = index.peerByPort.get(source.getBlockPos());
        if (directPeer != null) affected.add(directPeer);
        for (CargoDockingPortBlockEntity port : index.resolve(level, affected)) {
            if (port != source && port.clearLocalPairingState()) port.notifyUpdate();
        }
    }

    static boolean hasDockBetween(ServerLevel level, CargoDockingPortBlockEntity first,
                                  CargoDockingPortBlockEntity second) {
        StructurePair pair = StructurePair.of(structureId(first), structureId(second));
        if (pair == null) return false;
        LevelIndex index = LEVELS.get(level);
        return index != null && !index.docksByStructures.getOrDefault(pair, Set.of()).isEmpty();
    }

    private static UUID structureId(CargoDockingPortBlockEntity port) {
        SubLevel subLevel = port == null ? null : port.getLatestSubLevel();
        return subLevel == null ? null : subLevel.getUniqueId();
    }

    private static Vec3 globalPosition(ServerLevel level, CargoDockingPortBlockEntity port) {
        return Sable.HELPER.projectOutOfSubLevel(level, port.getDockingSurfacePosition());
    }

    static final class LevelIndex {
        private final Set<BlockPos> positions = new HashSet<>();
        private final DockingEndpointSpatialTracker<BlockPos> spatial =
            new DockingEndpointSpatialTracker<>();
        private final Map<CargoDockingGroupKey, Set<BlockPos>> byGroup = new HashMap<>();
        private final Map<BlockPos, CargoDockingGroupKey> groupByPosition = new HashMap<>();
        private final Map<BlockPos, BlockPos> peerByPort = new HashMap<>();
        private final Map<BlockPos, Set<BlockPos>> referencesByTarget = new HashMap<>();
        private final Map<StructurePair, Set<BlockPos>> docksByStructures = new HashMap<>();
        private final Map<BlockPos, StructurePair> structurePairByPort = new HashMap<>();
        private final Map<BlockPos, CargoDockingGroupKey> owningGroupByPassivePort = new HashMap<>();
        private final Map<BlockPos, CargoDockingGroupKey> supportOwnerByPassivePort = new HashMap<>();

        private void register(ServerLevel level, CargoDockingPortBlockEntity port) {
            BlockPos pos = port.getBlockPos().immutable();
            this.positions.add(pos);
            SubLevel subLevel = port.getLatestSubLevel();
            UUID structureId = subLevel == null ? null : subLevel.getUniqueId();
            Vec3 localPosition = port.getDockingSurfacePosition();
            this.spatial.register(pos, structureId, localPosition,
                globalPosition(level, port));
            this.updateGroup(port);
        }

        private void registerIfAbsent(ServerLevel level, CargoDockingPortBlockEntity port) {
            SubLevel subLevel = port.getLatestSubLevel();
            UUID structureId = subLevel == null ? null : subLevel.getUniqueId();
            if (structureId == null) return;
            Vec3 localPosition = port.getDockingSurfacePosition();
            if (!this.spatial.matches(port.getBlockPos(), structureId, localPosition)) {
                this.register(level, port);
            }
        }

        private void updateGroup(CargoDockingPortBlockEntity port) {
            BlockPos pos = port.getBlockPos().immutable();
            CargoDockingGroupKey next = CargoDockingGroupKey.from(port);
            CargoDockingGroupKey previous = next == null
                ? this.groupByPosition.remove(pos) : this.groupByPosition.put(pos, next);
            if (previous != null && !previous.equals(next)) removeFrom(this.byGroup, previous, pos);
            if (next != null) this.byGroup.computeIfAbsent(next, ignored -> new HashSet<>()).add(pos);
        }

        private List<CargoDockingPortBlockEntity> resolve(ServerLevel level, Iterable<BlockPos> positions) {
            List<CargoDockingPortBlockEntity> result = new ArrayList<>();
            List<BlockPos> stale = new ArrayList<>();
            for (BlockPos pos : List.copyOf(toCollection(positions))) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof CargoDockingPortBlockEntity port) result.add(port);
                else stale.add(pos);
            }
            stale.forEach(this::remove);
            return result;
        }

        private static Set<BlockPos> toCollection(Iterable<BlockPos> values) {
            Set<BlockPos> copy = new HashSet<>();
            values.forEach(copy::add);
            return copy;
        }

        private void recordPeer(BlockPos source, BlockPos target) {
            clearPeer(source);
            this.peerByPort.put(source.immutable(), target.immutable());
            this.referencesByTarget.computeIfAbsent(target.immutable(), ignored -> new HashSet<>())
                .add(source.immutable());
        }

        private void clearPeer(BlockPos source) {
            BlockPos target = this.peerByPort.remove(source);
            if (target != null) removeFrom(this.referencesByTarget, target, source);
            StructurePair pair = this.structurePairByPort.remove(source);
            if (pair != null) removeFrom(this.docksByStructures, pair, source);
        }

        void recordOwningGroup(BlockPos passivePortPos, CargoDockingGroupKey groupKey) {
            this.owningGroupByPassivePort.put(passivePortPos.immutable(), groupKey);
        }

        CargoDockingGroupKey owningGroup(BlockPos passivePortPos) {
            return passivePortPos == null ? null : this.owningGroupByPassivePort.get(passivePortPos);
        }

        void clearOwningGroup(BlockPos passivePortPos, CargoDockingGroupKey expectedGroup) {
            if (passivePortPos == null) return;
            if (expectedGroup == null) this.owningGroupByPassivePort.remove(passivePortPos);
            else this.owningGroupByPassivePort.remove(passivePortPos, expectedGroup);
        }

        void recordSupportOwner(BlockPos passivePortPos, CargoDockingGroupKey groupKey) {
            this.supportOwnerByPassivePort.put(passivePortPos.immutable(), groupKey);
        }

        CargoDockingGroupKey supportOwner(BlockPos passivePortPos) {
            return passivePortPos == null ? null : this.supportOwnerByPassivePort.get(passivePortPos);
        }

        void clearSupportOwner(BlockPos passivePortPos, CargoDockingGroupKey expectedGroup) {
            if (passivePortPos == null) return;
            if (expectedGroup == null) this.supportOwnerByPassivePort.remove(passivePortPos);
            else this.supportOwnerByPassivePort.remove(passivePortPos, expectedGroup);
        }

        void remove(BlockPos pos) {
            this.positions.remove(pos);
            this.spatial.unregister(pos);
            CargoDockingGroupKey group = this.groupByPosition.remove(pos);
            if (group != null) removeFrom(this.byGroup, group, pos);
            clearPeer(pos);
            Set<BlockPos> sources = this.referencesByTarget.remove(pos);
            if (sources != null) {
                for (BlockPos source : sources) {
                    this.peerByPort.remove(source);
                    StructurePair pair = this.structurePairByPort.remove(source);
                    if (pair != null) removeFrom(this.docksByStructures, pair, source);
                }
            }
            this.owningGroupByPassivePort.remove(pos);
            this.supportOwnerByPassivePort.remove(pos);
        }

        private static <K> void removeFrom(Map<K, Set<BlockPos>> index, K key, BlockPos pos) {
            Set<BlockPos> members = index.get(key);
            if (members == null) return;
            members.remove(pos);
            if (members.isEmpty()) index.remove(key);
        }
    }

    private record StructurePair(UUID first, UUID second) {
        private static StructurePair of(UUID first, UUID second) {
            if (first == null || second == null || first.equals(second)) return null;
            return first.compareTo(second) <= 0
                ? new StructurePair(first, second) : new StructurePair(second, first);
        }
    }
}
