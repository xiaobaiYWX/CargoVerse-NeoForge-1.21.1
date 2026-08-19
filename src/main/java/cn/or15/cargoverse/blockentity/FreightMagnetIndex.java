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

/** Incremental spatial, reference, and structure-pair index for freight magnets. */
final class FreightMagnetIndex {
    private static final int MOVEMENT_REFRESH_BUDGET = 256;
    private static final Map<ServerLevel, LevelIndex> LEVELS = new WeakHashMap<>();

    private FreightMagnetIndex() {
    }

    static boolean register(ServerLevel level, FreightMagnetBlockEntity magnet) {
        if (level == null || magnet == null) return false;
        UUID structureId = structureId(magnet);
        if (structureId == null) return false;
        LEVELS.computeIfAbsent(level, ignored -> new LevelIndex())
            .register(level, magnet, structureId);
        return true;
    }

    static void unregister(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || pos == null) return;
        LevelIndex index = LEVELS.get(serverLevel);
        if (index == null) return;
        index.remove(pos);
        if (index.isEmpty()) LEVELS.remove(serverLevel);
    }

    static List<FreightMagnetBlockEntity> nearby(ServerLevel level,
                                                  FreightMagnetBlockEntity source,
                                                  double range) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        UUID sourceStructure = structureId(source);
        if (sourceStructure != null) index.register(level, source, sourceStructure);
        index.spatial.refreshBudget(level.getGameTime(), MOVEMENT_REFRESH_BUDGET,
            structureId -> DockingEndpointSpatialTracker.sableTransform(level, structureId));
        index.spatial.refreshStructure(source.getBlockPos(), level.getGameTime(),
            structureId -> DockingEndpointSpatialTracker.sableTransform(level, structureId));
        Vec3 center = index.spatial.globalPosition(source.getBlockPos());
        if (center == null) center = globalPosition(level, source.getBlockPos());
        int radius = Math.max(1, Mth.ceil(range / 16.0D));
        int centerX = Mth.floor(center.x) >> 4;
        int centerZ = Mth.floor(center.z) >> 4;
        Set<BlockPos> candidates = new HashSet<>();
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                candidates.addAll(index.spatial.inChunk(ChunkPos.asLong(x, z)));
            }
        }
        List<FreightMagnetBlockEntity> result = index.resolve(level, candidates);
        result.remove(source);
        return result;
    }

    static void setTarget(ServerLevel level, BlockPos source, BlockPos target) {
        LevelIndex index = LEVELS.get(level);
        if (index != null) index.setTarget(source, target);
    }

    static void recordPair(ServerLevel level, FreightMagnetBlockEntity first,
                           FreightMagnetBlockEntity second) {
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        UUID firstStructure = structureId(first);
        UUID secondStructure = structureId(second);
        if (firstStructure != null) index.register(level, first, firstStructure);
        if (secondStructure != null) index.register(level, second, secondStructure);
        index.recordPair(first.getBlockPos(), second.getBlockPos(),
            StructurePair.of(firstStructure, secondStructure));
    }

    static void clearPair(ServerLevel level, BlockPos source) {
        LevelIndex index = LEVELS.get(level);
        if (index != null) index.clearPair(source);
    }

    static void clearReferencesTo(ServerLevel level, BlockPos removed) {
        LevelIndex index = LEVELS.get(level);
        if (index == null) return;
        Set<BlockPos> affected = index.referencesTo(removed);
        for (FreightMagnetBlockEntity magnet : index.resolve(level, affected)) {
            if (!magnet.getBlockPos().equals(removed)) magnet.clearReferenceTo(removed);
        }
    }

    static boolean hasDockBetween(ServerLevel level,
                                  FreightMagnetBlockEntity first,
                                  FreightMagnetBlockEntity second) {
        StructurePair pair = StructurePair.of(structureId(first), structureId(second));
        if (pair == null) return false;
        LevelIndex index = LEVELS.get(level);
        return index != null && index.hasDock(pair);
    }

    private static UUID structureId(FreightMagnetBlockEntity magnet) {
        SubLevel subLevel = magnet == null ? null : magnet.getSubLevel();
        return subLevel == null ? null : subLevel.getUniqueId();
    }

    private static Vec3 globalPosition(ServerLevel level, BlockPos pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(pos));
    }

    static final class LevelIndex {
        private final Set<BlockPos> positions = new HashSet<>();
        private final DockingEndpointSpatialTracker<BlockPos> spatial =
            new DockingEndpointSpatialTracker<>();
        private final Map<BlockPos, BlockPos> targetByMagnet = new HashMap<>();
        private final Map<BlockPos, BlockPos> peerByMagnet = new HashMap<>();
        private final Map<BlockPos, Set<BlockPos>> referencesByTarget = new HashMap<>();
        private final Map<StructurePair, Set<BlockPos>> docksByStructures = new HashMap<>();
        private final Map<BlockPos, StructurePair> structurePairByMagnet = new HashMap<>();

        private void register(ServerLevel level, FreightMagnetBlockEntity magnet, UUID structureId) {
            BlockPos pos = magnet.getBlockPos().immutable();
            this.positions.add(pos);
            Vec3 localPosition = Vec3.atCenterOf(pos);
            if (!this.spatial.matches(pos, structureId, localPosition)) {
                this.spatial.register(pos, structureId, localPosition,
                    globalPosition(level, pos));
            }
        }

        private List<FreightMagnetBlockEntity> resolve(ServerLevel level, Iterable<BlockPos> positions) {
            List<FreightMagnetBlockEntity> result = new ArrayList<>();
            List<BlockPos> stale = new ArrayList<>();
            for (BlockPos pos : copy(positions)) {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof FreightMagnetBlockEntity magnet) result.add(magnet);
                else stale.add(pos);
            }
            stale.forEach(this::remove);
            return result;
        }

        void setTarget(BlockPos source, BlockPos target) {
            if (source == null) return;
            BlockPos previous = target == null
                ? this.targetByMagnet.remove(source) : this.targetByMagnet.put(source.immutable(), target.immutable());
            if (previous != null) removeReference(source, previous);
            if (target != null) addReference(source, target);
        }

        void recordPair(BlockPos first, BlockPos second, StructurePair structures) {
            clearPair(first);
            clearPair(second);
            BlockPos firstPos = first.immutable();
            BlockPos secondPos = second.immutable();
            this.peerByMagnet.put(firstPos, secondPos);
            this.peerByMagnet.put(secondPos, firstPos);
            addReference(firstPos, secondPos);
            addReference(secondPos, firstPos);
            if (structures == null) return;
            this.structurePairByMagnet.put(firstPos, structures);
            this.structurePairByMagnet.put(secondPos, structures);
            Set<BlockPos> docks = this.docksByStructures.computeIfAbsent(structures, ignored -> new HashSet<>());
            docks.add(firstPos);
            docks.add(secondPos);
        }

        void clearPair(BlockPos source) {
            if (source == null) return;
            BlockPos peer = this.peerByMagnet.remove(source);
            if (peer != null && source.equals(this.peerByMagnet.get(peer))) this.peerByMagnet.remove(peer);
            removeReference(source, peer);
            removeReference(peer, source);

            StructurePair pair = this.structurePairByMagnet.remove(source);
            if (peer != null) this.structurePairByMagnet.remove(peer);
            if (pair != null) {
                Set<BlockPos> docks = this.docksByStructures.get(pair);
                if (docks != null) {
                    docks.remove(source);
                    if (peer != null) docks.remove(peer);
                    if (docks.isEmpty()) this.docksByStructures.remove(pair);
                }
            }
        }

        private void addReference(BlockPos source, BlockPos target) {
            if (source == null || target == null) return;
            this.referencesByTarget.computeIfAbsent(target.immutable(), ignored -> new HashSet<>())
                .add(source.immutable());
        }

        private void removeReference(BlockPos source, BlockPos target) {
            if (source == null || target == null || stillReferences(source, target)) return;
            removeFrom(this.referencesByTarget, target, source);
        }

        private boolean stillReferences(BlockPos source, BlockPos target) {
            return target.equals(this.targetByMagnet.get(source)) || target.equals(this.peerByMagnet.get(source));
        }

        Set<BlockPos> referencesTo(BlockPos target) {
            return Set.copyOf(this.referencesByTarget.getOrDefault(target, Set.of()));
        }

        BlockPos peerOf(BlockPos source) {
            return this.peerByMagnet.get(source);
        }

        boolean hasDock(StructurePair pair) {
            return pair != null && !this.docksByStructures.getOrDefault(pair, Set.of()).isEmpty();
        }

        private void remove(BlockPos pos) {
            this.positions.remove(pos);
            this.spatial.unregister(pos);
            setTarget(pos, null);
            clearPair(pos);
            Set<BlockPos> sources = this.referencesByTarget.remove(pos);
            if (sources != null) {
                for (BlockPos source : sources) {
                    this.targetByMagnet.remove(source, pos);
                    this.peerByMagnet.remove(source, pos);
                    this.structurePairByMagnet.remove(source);
                }
            }
        }

        private boolean isEmpty() {
            return this.positions.isEmpty();
        }

        private static Set<BlockPos> copy(Iterable<BlockPos> positions) {
            Set<BlockPos> copy = new HashSet<>();
            positions.forEach(copy::add);
            return copy;
        }

        private static <K> void removeFrom(Map<K, Set<BlockPos>> index, K key, BlockPos pos) {
            Set<BlockPos> values = index.get(key);
            if (values == null) return;
            values.remove(pos);
            if (values.isEmpty()) index.remove(key);
        }
    }

    record StructurePair(UUID first, UUID second) {
        static StructurePair of(UUID first, UUID second) {
            if (first == null || second == null || first.equals(second)) return null;
            return first.compareTo(second) <= 0
                ? new StructurePair(first, second) : new StructurePair(second, first);
        }
    }
}
