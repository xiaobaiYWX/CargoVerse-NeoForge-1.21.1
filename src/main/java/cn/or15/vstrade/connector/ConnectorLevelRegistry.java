package cn.or15.vstrade.connector;

import cn.or15.vstrade.blockentity.CargoConnectorBlockEntity;
import cn.or15.vstrade.blockentity.ShipConnectorBlockEntity;
import cn.or15.vstrade.vs.VsJsApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.mod.api.ValkyrienSkies;
import org.valkyrienskies.mod.common.VSGameUtilsKt;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ConnectorLevelRegistry {
    private static final double FACE_ALIGNMENT_MIN_FORWARD = -0.05D;
    private static final double FACE_ALIGNMENT_MAX_LATERAL = 1.25D;
    private static final long PERIODIC_RECOMPUTE_INTERVAL = 10L;
    private static final VsJsApi VS = new VsJsApi();
    private static final Map<ResourceKey<Level>, Set<Long>> PREVIOUS_ATTACHED_SHIPS = new ConcurrentHashMap<>();
    private static final Set<ResourceKey<Level>> DIRTY_DIMENSIONS = ConcurrentHashMap.newKeySet();
    private static final Map<ResourceKey<Level>, Long> LAST_RECOMPUTE_GAME_TIME = new ConcurrentHashMap<>();

    private ConnectorLevelRegistry() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (!shouldRecompute(level)) {
            return;
        }
        ConnectorConfig config = ConnectorConfigReloadListener.INSTANCE.get();
        List<SourceConnectorData> sources = collectSources(level);
        List<TargetConnectorData> targets = collectTargets(level);

        Map<BlockPos, ConnectorAssignment> assignmentsBySource = computeAssignments(sources, targets, config);
        Map<Long, List<ConnectorPair>> nextPairsByShip = new HashMap<>();
        Map<Long, LoadedServerShip> loadedShipsById = new HashMap<>();

        for (SourceConnectorData source : sources) {
            if (source.loadedShip() != null) {
                loadedShipsById.put(source.shipId(), source.loadedShip());
            }
            ConnectorAssignment assignment = assignmentsBySource.get(source.pos());
            if (assignment == null) {
                source.blockEntity().syncUnlinked();
                continue;
            }
            source.blockEntity().syncMatchedTarget(assignment.targetPos(), assignment.targetShipId());
            if (assignment.targetLoadedShip() != null && source.loadedShip() != null) {
                loadedShipsById.put(assignment.targetShipId(), assignment.targetLoadedShip());
                nextPairsByShip
                    .computeIfAbsent(source.shipId(), ignored -> new ArrayList<>())
                    .add(new ConnectorPair(
                        source.shipId(),
                        source.pos(),
                        source.facing(),
                        source.power(),
                        1,
                        assignment.targetShipId(),
                        assignment.targetPos(),
                        assignment.targetFacing(),
                        assignment.targetPower(),
                        -1
                    ));
                nextPairsByShip
                    .computeIfAbsent(assignment.targetShipId(), ignored -> new ArrayList<>())
                    .add(new ConnectorPair(
                        assignment.targetShipId(),
                        assignment.targetPos(),
                        assignment.targetFacing(),
                        assignment.targetPower(),
                        -1,
                        source.shipId(),
                        source.pos(),
                        source.facing(),
                        source.power(),
                        1
                ));
            }
        }
        for (TargetConnectorData target : targets) {
            if (target.loadedShip() != null) {
                loadedShipsById.put(target.shipId(), target.loadedShip());
            }
        }
        for (Map.Entry<Long, LoadedServerShip> entry : loadedShipsById.entrySet()) {
            CargoConnectorAttachment.ensureAttachmentExists(level, entry.getValue());
            CargoConnectorAttachment attachment = entry.getValue().getAttachment(CargoConnectorAttachment.class);
            if (attachment != null) {
                attachment.replacePairs(nextPairsByShip.getOrDefault(entry.getKey(), java.util.List.of()));
            }
        }
        Set<Long> currentAttachedShips = new HashSet<>(loadedShipsById.keySet());
        Set<Long> previousAttachedShips = PREVIOUS_ATTACHED_SHIPS.getOrDefault(level.dimension(), java.util.Set.of());
        Set<Long> shipsToRefresh = new HashSet<>(previousAttachedShips);
        shipsToRefresh.addAll(currentAttachedShips);
        for (Long shipId : shipsToRefresh) {
            Ship ship = ValkyrienSkies.api().getServerShipWorld().getLoadedShips().getById(shipId);
            if (ship instanceof LoadedServerShip loadedShip) {
                CargoConnectorAttachment.ensureAttachmentExists(level, loadedShip);
                CargoConnectorAttachment attachment = loadedShip.getAttachment(CargoConnectorAttachment.class);
                if (attachment != null) {
                    attachment.replacePairs(nextPairsByShip.getOrDefault(shipId, java.util.List.of()));
                }
            }
        }
        PREVIOUS_ATTACHED_SHIPS.put(level.dimension(), currentAttachedShips);

        for (TargetConnectorData target : targets) {
            ConnectorAssignment assignment = findAssignmentForTarget(assignmentsBySource, target.pos());
            if (assignment == null) {
                target.blockEntity().syncUnlinked();
                continue;
            }
            target.blockEntity().syncLinkedSource(assignment.sourcePos(), assignment.sourceShipId());
        }
    }

    public static void markDirty(ResourceKey<Level> dimension) {
        if (dimension != null) {
            DIRTY_DIMENSIONS.add(dimension);
        }
    }

    private static boolean shouldRecompute(ServerLevel level) {
        ResourceKey<Level> dimension = level.dimension();
        long gameTime = level.getGameTime();
        long lastTime = LAST_RECOMPUTE_GAME_TIME.getOrDefault(dimension, Long.MIN_VALUE);
        boolean dirty = DIRTY_DIMENSIONS.remove(dimension);
        if (!dirty && gameTime - lastTime < PERIODIC_RECOMPUTE_INTERVAL) {
            return false;
        }
        LAST_RECOMPUTE_GAME_TIME.put(dimension, gameTime);
        return true;
    }

    private static List<SourceConnectorData> collectSources(ServerLevel level) {
        List<SourceConnectorData> sources = new ArrayList<>();
        for (BlockPos pos : ShipConnectorRegistry.get(level.dimension())) {
            if (!(level.getBlockEntity(pos) instanceof ShipConnectorBlockEntity blockEntity)) {
                continue;
            }
            boolean blockPowered = level.getBlockState(pos).hasProperty(cn.or15.vstrade.block.ShipConnectorBlock.POWERED)
                && level.getBlockState(pos).getValue(cn.or15.vstrade.block.ShipConnectorBlock.POWERED);
            Ship ship = VS.getShipManagingBlock(level, pos);
            if (ship == null) {
                blockEntity.syncUnlinked();
                continue;
            }
            LoadedServerShip loadedShip = VSGameUtilsKt.getLoadedShipManagingPos(level, pos);
            long shipId = loadedShip != null ? loadedShip.getId() : ship.getId();
            if (!blockPowered) {
                blockEntity.syncUnlinked();
                continue;
            }
            if (!blockEntity.hasLinkedTarget() && !blockEntity.shouldAttemptSearch(level.getGameTime())) {
                continue;
            }
            Direction facing = blockEntity.getSourceFacing();
            sources.add(new SourceConnectorData(
                pos.immutable(),
                shipId,
                facing,
                Math.max(1, level.getBestNeighborSignal(pos)),
                ConnectorWorldHelper.getWorldCenter(level, pos),
                ConnectorWorldHelper.getWorldFaceCenter(level, pos, facing),
                loadedShip,
                blockEntity
            ));
        }
        return sources;
    }

    private static List<TargetConnectorData> collectTargets(ServerLevel level) {
        List<TargetConnectorData> targets = new ArrayList<>();
        for (BlockPos pos : CargoConnectorRegistry.get(level.dimension())) {
            if (!(level.getBlockEntity(pos) instanceof CargoConnectorBlockEntity blockEntity)) {
                continue;
            }
            boolean blockPowered = level.getBlockState(pos).hasProperty(cn.or15.vstrade.block.CargoConnectorBlock.POWERED)
                && level.getBlockState(pos).getValue(cn.or15.vstrade.block.CargoConnectorBlock.POWERED);
            Ship ship = VS.getShipManagingBlock(level, pos);
            if (ship == null) {
                blockEntity.syncUnlinked();
                continue;
            }
            Direction facing = blockEntity.getTargetFacing();
            LoadedServerShip loadedShip = VSGameUtilsKt.getLoadedShipManagingPos(level, pos);
            long shipId = loadedShip != null ? loadedShip.getId() : ship.getId();
            if (!blockPowered) {
                blockEntity.syncUnlinked();
                continue;
            }
            targets.add(new TargetConnectorData(
                pos.immutable(),
                shipId,
                facing,
                Math.max(1, level.getBestNeighborSignal(pos)),
                ConnectorWorldHelper.getWorldCenter(level, pos),
                ConnectorWorldHelper.getWorldFaceCenter(level, pos, facing),
                loadedShip,
                blockEntity
            ));
        }
        return targets;
    }

    private static Map<BlockPos, ConnectorAssignment> computeAssignments(List<SourceConnectorData> sources,
                                                                         List<TargetConnectorData> targets,
                                                                         ConnectorConfig config) {
        double maxDistanceSq = (double) config.lockRange() * config.lockRange();
        Map<BlockPos, TargetConnectorData> targetsByPos = new HashMap<>();
        Map<GridCell, List<TargetConnectorData>> targetsByCell = new HashMap<>();
        double cellSize = Math.max(4.0D, config.lockRange() + 2.0D);
        for (TargetConnectorData target : targets) {
            targetsByPos.put(target.pos(), target);
            targetsByCell.computeIfAbsent(GridCell.from(target.faceCenter(), cellSize), ignored -> new ArrayList<>()).add(target);
        }

        Map<BlockPos, ConnectorAssignment> assignedBySource = new HashMap<>();
        Set<BlockPos> assignedTargets = new HashSet<>();

        // Keep existing links stable once formed, much like createpropulsion's
        // pair registry. Initial lock still uses lock_range, but established
        // pairs are allowed to persist while the ships move around.
        for (SourceConnectorData source : sources) {
            BlockPos currentTargetPos = source.blockEntity().getLinkedTarget();
            if (currentTargetPos == null) {
                continue;
            }
            TargetConnectorData target = targetsByPos.get(currentTargetPos);
            if (target == null) {
                continue;
            }
            if (assignedTargets.contains(target.pos())) {
                continue;
            }
            if (source.blockEntity().getLinkedTargetShipId() != target.shipId()) {
                continue;
            }
            if (!source.pos().equals(target.blockEntity().getLinkedSource())) {
                continue;
            }
            if (target.blockEntity().getLinkedSourceShipId() != source.shipId()) {
                continue;
            }
            double currentDistanceSq = source.faceCenter().distanceSquared(target.faceCenter());
            if (currentDistanceSq > maxDistanceSq) {
                continue;
            }
            assignedBySource.put(
                source.pos(),
                new ConnectorAssignment(
                    source.pos(),
                    source.shipId(),
                    target.pos(),
                    target.shipId(),
                    target.facing(),
                    target.power(),
                    target.loadedShip()
                )
            );
            assignedTargets.add(target.pos());
        }

        List<ConnectorCandidate> candidates = new ArrayList<>();
        for (SourceConnectorData source : sources) {
            if (assignedBySource.containsKey(source.pos())) {
                continue;
            }
            GridCell sourceCell = GridCell.from(source.faceCenter(), cellSize);
            for (TargetConnectorData target : collectNearbyTargets(targetsByCell, sourceCell)) {
                if (assignedTargets.contains(target.pos())) {
                    continue;
                }
                if (source.shipId() == target.shipId()) {
                    continue;
                }
                if (!isFaceAligned(source, target)) {
                    continue;
                }
                double distanceSq = source.faceCenter().distanceSquared(target.faceCenter());
                if (distanceSq > maxDistanceSq) {
                    continue;
                }
                candidates.add(new ConnectorCandidate(source, target, distanceSq));
            }
        }
        candidates.sort(Comparator.comparingDouble(ConnectorCandidate::distanceSq));
        for (ConnectorCandidate candidate : candidates) {
            if (assignedBySource.containsKey(candidate.source().pos()) || assignedTargets.contains(candidate.target().pos())) {
                continue;
            }
            assignedBySource.put(
                candidate.source().pos(),
                new ConnectorAssignment(
                    candidate.source().pos(),
                    candidate.source().shipId(),
                    candidate.target().pos(),
                    candidate.target().shipId(),
                    candidate.target().facing(),
                    candidate.target().power(),
                    candidate.target().loadedShip()
                )
            );
            assignedTargets.add(candidate.target().pos());
        }
        return assignedBySource;
    }

    private static List<TargetConnectorData> collectNearbyTargets(Map<GridCell, List<TargetConnectorData>> targetsByCell, GridCell sourceCell) {
        List<TargetConnectorData> nearby = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    GridCell cell = new GridCell(sourceCell.x() + dx, sourceCell.y() + dy, sourceCell.z() + dz);
                    List<TargetConnectorData> bucket = targetsByCell.get(cell);
                    if (bucket != null && !bucket.isEmpty()) {
                        nearby.addAll(bucket);
                    }
                }
            }
        }
        return nearby;
    }

    private static ConnectorAssignment findAssignmentForTarget(Map<BlockPos, ConnectorAssignment> assignmentsBySource, BlockPos targetPos) {
        for (ConnectorAssignment assignment : assignmentsBySource.values()) {
            if (assignment.targetPos().equals(targetPos)) {
                return assignment;
            }
        }
        return null;
    }

    private static boolean isFaceAligned(SourceConnectorData source, TargetConnectorData target) {
        Vector3d delta = new Vector3d(target.faceCenter()).sub(source.faceCenter());
        double forwardFromSource =
            delta.x * source.facing().getStepX() +
            delta.y * source.facing().getStepY() +
            delta.z * source.facing().getStepZ();
        double forwardFromTarget =
            (-delta.x) * target.facing().getStepX() +
            (-delta.y) * target.facing().getStepY() +
            (-delta.z) * target.facing().getStepZ();
        if (forwardFromSource < FACE_ALIGNMENT_MIN_FORWARD || forwardFromTarget < FACE_ALIGNMENT_MIN_FORWARD) {
            return false;
        }
        double totalLengthSq = delta.lengthSquared();
        double forward = Math.max(0.0D, Math.min(forwardFromSource, forwardFromTarget));
        double lateralSq = Math.max(0.0D, totalLengthSq - forward * forward);
        return lateralSq <= FACE_ALIGNMENT_MAX_LATERAL * FACE_ALIGNMENT_MAX_LATERAL;
    }

    private record SourceConnectorData(
        BlockPos pos,
        long shipId,
        Direction facing,
        int power,
        Vector3d center,
        Vector3d faceCenter,
        LoadedServerShip loadedShip,
        ShipConnectorBlockEntity blockEntity
    ) {
    }

    private record TargetConnectorData(
        BlockPos pos,
        long shipId,
        Direction facing,
        int power,
        Vector3d center,
        Vector3d faceCenter,
        LoadedServerShip loadedShip,
        CargoConnectorBlockEntity blockEntity
    ) {
    }

    private record ConnectorCandidate(
        SourceConnectorData source,
        TargetConnectorData target,
        double distanceSq
    ) {
    }

    private record ConnectorAssignment(
        BlockPos sourcePos,
        long sourceShipId,
        BlockPos targetPos,
        long targetShipId,
        Direction targetFacing,
        int targetPower,
        LoadedServerShip targetLoadedShip
    ) {
    }

    private record GridCell(int x, int y, int z) {
        private static GridCell from(Vector3d pos, double cellSize) {
            return new GridCell(
                floorDiv(pos.x, cellSize),
                floorDiv(pos.y, cellSize),
                floorDiv(pos.z, cellSize)
            );
        }

        private static int floorDiv(double value, double cellSize) {
            return (int) java.lang.Math.floor(value / cellSize);
        }
    }
}
