package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoRailBlock;
import cn.or15.vstrade.block.CargoRailInterfaceBlock;
import cn.or15.vstrade.mixin.sable.MassTrackerAccessor;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Runtime controller for cargo rails. Sable handles are deliberately transient;
 * logical attachments are persisted separately and rebuilt after loading.
 *
 * <p>It deliberately persists no constraint handles. Loaded, collinear rail
 * blocks are grouped and only the stable controller of each group scans, so
 * adding rail length does not create one spatial scan per rail block.</p>
 */
final class CargoRailManager {
    /** Reserved per-dimension identifier for constraints whose first body is Sable's static world. */
    private static final UUID STATIC_WORLD_ID = new UUID(0L, 0L);
    // Measured from the piston-head surface anchor, not from the block center.
    // Must stay below sqrt(0.5^2 + 0.5^2), otherwise a side-facing interface
    // beside the rail can still enter the capture volume.
    private static final double CAPTURE_DISTANCE = 0.60D;
    private static final double DETACH_MARGIN = 0.70D;
    private static final double MAX_LATERAL_HOLD_ERROR = 1.25D;
    private static final double MAX_CAPTURE_RELATIVE_SPEED = 8.0D;
    private static final double MAX_CAPTURE_RELATIVE_ANGULAR_SPEED = 2.5D;
    /** The model's S/N axis may point either way along the unsigned rail axis. */
    private static final double MIN_INTERFACE_RAIL_AXIS_DOT = Math.cos(Math.toRadians(15.0D));
    private static final long SEARCH_INTERVAL = 5L;
    private static final long RECAPTURE_COOLDOWN = 20L;
    private static final int RESTORE_BUDGET_PER_TICK = 32;
    private static final long RESTORE_MAX_BACKOFF = 200L;
    /**
     * A new slider may enter a rail only through the main-block-sized world-space
     * box around a topological open endpoint.  This is intentionally independent
     * from the spatial-bucket size: buckets only find candidates and must never
     * become part of the gameplay capture volume.
     */
    private static final double CAPTURE_ENDPOINT_RANGE = 0.85D;
    private static final double INTERFACE_INDEX_CELL_SIZE = 4.0D;
    private static final int ALIGNMENT_TICKS = 8;
    /** Fraction of axial relative velocity retained by one physics tick. */
    private static final double RAIL_DAMPING_RETAINED_VELOCITY = 0.90D;
    /** Physical rail centerline sits 10 model pixels below the visible rail model. */
    private static final double PHYSICS_RAIL_NORMAL_OFFSET = 10.0D / 16.0D;
    /** Avoid keeping a constrained body awake for imperceptible rail motion. */
    private static final double RAIL_DAMPING_STOP_THRESHOLD = 0.02D;

    private static final EnumSet<ConstraintJointAxis> SLIDING_LOCKS = EnumSet.of(
        ConstraintJointAxis.LINEAR_Y,
        ConstraintJointAxis.LINEAR_Z,
        ConstraintJointAxis.ANGULAR_X,
        ConstraintJointAxis.ANGULAR_Y,
        ConstraintJointAxis.ANGULAR_Z
    );

    private static final Map<Level, LevelState> LEVELS = new WeakHashMap<>();

    private CargoRailManager() {
    }

    static void register(ServerLevel level, CargoRailBlockEntity blockEntity) {
        LevelState state = LEVELS.computeIfAbsent(level, ignored -> new LevelState());
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        Map<BlockPos, CargoRailBlockEntity> target = rail ? state.rails : state.interfaces;
        if (target.putIfAbsent(blockEntity.getBlockPos().immutable(), blockEntity) == null && rail) {
            List<CargoRailPathSavedData.Path> adjacent = CargoRailPathSavedData.get(level).all().stream()
                .filter(path -> path.startNode().equals(blockEntity.getBlockPos())
                    || path.endNode().equals(blockEntity.getBlockPos()))
                .toList();
            blockEntity.synchronizePaths(adjacent);
            state.groupsDirty = true;
        } else if (!rail) {
            state.updateInterfaceIndex(level, blockEntity);
            state.expediteRestore(blockEntity.getBlockPos());
        }
    }

    static void tick(ServerLevel level, CargoRailBlockEntity blockEntity) {
        register(level, blockEntity);
        LevelState state = LEVELS.get(level);
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        if (!rail) return;

        state.ensureGroups(level);
        long gameTime = level.getGameTime();
        for (RailGroup group : state.groupsAtNode.getOrDefault(blockEntity.getBlockPos(), List.of())) {
            if (!group.controller.equals(blockEntity.getBlockPos())) continue;
            Long previousTick = state.lastGroupTick.put(group.pathId, gameTime);
            if (previousTick != null && previousTick == gameTime) continue;
            state.synchronizeGroupPower(level, group);
            state.validateConnections(level, group, gameTime);
        }
        if (Math.floorMod(gameTime, SEARCH_INTERVAL) == 0L
            && state.lastCaptureTick != gameTime) {
            state.lastCaptureTick = gameTime;
            state.captureNearestInterfaces(level, gameTime);
        }
    }

    /** Rebuild persisted Sable handles before this level advances physics. */
    static void prePhysicsTick(ServerLevel level, double timeStep) {
        LevelState state = LEVELS.get(level);
        if (state == null) return;
        state.ensureGroups(level);
        long gameTime = level.getGameTime();
        state.restorePersistentAttachments(level, gameTime);
        state.applySlidingDamping(level);
    }

    /**
     * Called from Sable immediately before its native rigid body is removed.
     * Block-entity unload callbacks happen after this point and are too late to
     * remove constraints safely.
     */
    static void beforeSubLevelRemoved(ServerSubLevel cargo) {
        if (cargo == null || cargo.getLevel() == null) return;
        ServerLevel level = cargo.getLevel();
        LevelState state = LEVELS.get(level);
        if (state == null) return;
        long gameTime = level.getGameTime();
        UUID cargoId = cargo.getUniqueId();
        RailConnection indexed = cargoId == null ? null : state.connectionByCargoId.get(cargoId);
        List<BlockPos> attached = indexed == null ? List.of() : List.of(indexed.interfacePos);
        for (BlockPos interfacePos : attached) {
            state.persistBeforeInterfaceUnload(level, interfacePos);
            state.releaseByInterface(level, interfacePos, gameTime, false);
        }
    }

    static void unregister(ServerLevel level, CargoRailBlockEntity blockEntity) {
        LevelState state = LEVELS.get(level);
        if (state == null) return;
        BlockPos pos = blockEntity.getBlockPos();
        if (state.rails.remove(pos, blockEntity)) {
            state.groupsDirty = true;
        }
        if (state.interfaces.get(pos) == blockEntity) {
            state.persistBeforeInterfaceUnload(level, pos);
            state.interfaces.remove(pos, blockEntity);
            state.removeInterfaceIndex(pos);
            state.releaseByInterface(level, pos, level.getGameTime(), false);
        }
    }

    static void pathChanged(ServerLevel level) {
        LevelState state = LEVELS.get(level);
        if (state != null) {
            state.groupsDirty = true;
            state.expediteAllRestores();
        }
    }

    static void clearNodePaths(ServerLevel level, BlockPos pos) {
        List<CargoRailPathSavedData.Path> removedPaths = CargoRailPathSavedData.get(level).removeNode(pos);
        if (removedPaths.isEmpty()) return;
        Set<UUID> removedPathIds = removedPaths.stream().map(CargoRailPathSavedData.Path::id)
            .collect(java.util.stream.Collectors.toSet());
        CargoRailAttachmentSavedData.get(level).removePaths(List.copyOf(removedPathIds));
        for (CargoRailPathSavedData.Path path : removedPaths) {
            clearPathFromNode(level, path.startNode(), path.id());
            clearPathFromNode(level, path.endNode(), path.id());
        }
        LevelState state = LEVELS.get(level);
        if (state == null) return;
        state.groupsDirty = true;
        List<BlockPos> affectedInterfaces = removedPathIds.stream()
            .flatMap(pathId -> state.connectionsByPath.getOrDefault(pathId, Map.of()).keySet().stream())
            .distinct().toList();
        for (BlockPos interfacePos : affectedInterfaces) {
            state.release(level, interfacePos, level.getGameTime(), null, true);
        }
    }

    static void permanentlyRemove(ServerLevel level, BlockPos pos, boolean rail) {
        CargoRailAttachmentSavedData saved = CargoRailAttachmentSavedData.get(level);
        if (rail) saved.removeRail(pos);
        else saved.removeInterface(pos);
        List<CargoRailPathSavedData.Path> removedPaths = rail
            ? CargoRailPathSavedData.get(level).removeNode(pos) : List.of();
        if (!removedPaths.isEmpty()) {
            saved.removePaths(removedPaths.stream().map(CargoRailPathSavedData.Path::id).toList());
        }
        for (CargoRailPathSavedData.Path path : removedPaths) {
            clearPathFromNode(level, path.startNode(), path.id());
            clearPathFromNode(level, path.endNode(), path.id());
        }
        LevelState state = LEVELS.get(level);
        if (state == null) return;
        if (rail) {
            state.groupsDirty = true;
            Set<UUID> removedPathIds = removedPaths.stream().map(CargoRailPathSavedData.Path::id)
                .collect(java.util.stream.Collectors.toSet());
            Set<BlockPos> affected = new HashSet<>();
            for (UUID pathId : removedPathIds) {
                affected.addAll(state.connectionsByPath.getOrDefault(pathId, Map.of()).keySet());
            }
            List<BlockPos> affectedInterfaces = List.copyOf(affected);
            for (BlockPos interfacePos : affectedInterfaces) {
                state.release(level, interfacePos, level.getGameTime(), null, true);
            }
        } else {
            state.removeInterfaceIndex(pos);
            state.releaseByInterface(level, pos, level.getGameTime(), true);
        }
    }

    private static void clearPathFromNode(ServerLevel level, BlockPos node, UUID pathId) {
        if (level.getBlockEntity(node) instanceof CargoRailBlockEntity rail) rail.removePath(pathId);
    }

    private static final class LevelState {
        final Map<BlockPos, CargoRailBlockEntity> rails = new HashMap<>();
        final Map<BlockPos, CargoRailBlockEntity> interfaces = new HashMap<>();
        final Map<BlockPos, RailGroup> groupByRail = new HashMap<>();
        final Map<BlockPos, List<RailGroup>> groupsAtNode = new HashMap<>();
        final Map<UUID, RailGroup> groupsByPath = new HashMap<>();
        final List<RailGroup> groups = new ArrayList<>();
        final Map<UUID, Long> lastGroupTick = new HashMap<>();
        final Map<BlockPos, RailConnection> connections = new HashMap<>();
        final Map<UUID, Map<BlockPos, RailConnection>> connectionsByPath = new HashMap<>();
        final Map<UUID, RailConnection> connectionByCargoId = new HashMap<>();
        final Map<UUID, Boolean> poweredByPath = new HashMap<>();
        final Map<BlockPos, PendingRestore> pendingRestores = new HashMap<>();
        final List<RailEndpoint> captureEndpoints = new ArrayList<>();
        final Map<SpatialCell, Map<BlockPos, InterfaceCandidate>> interfacesByCell = new HashMap<>();
        final Map<BlockPos, SpatialCell> cellByInterface = new HashMap<>();
        final Map<BlockPos, Cooldown> cooldowns = new HashMap<>();
        boolean groupsDirty = true;
        boolean restoreQueueInitialized;
        long lastRestoreProcessTick = Long.MIN_VALUE;
        long lastCaptureTick = Long.MIN_VALUE;

        void ensureGroups(ServerLevel level) {
            if (!this.groupsDirty) return;
            this.groupsDirty = false;
            this.groupByRail.clear();
            this.groupsAtNode.clear();
            this.groupsByPath.clear();
            this.groups.clear();
            this.captureEndpoints.clear();
            this.lastGroupTick.clear();
            this.rails.entrySet().removeIf(entry -> !isRail(entry.getValue()));

            for (CargoRailPathSavedData.Path path : CargoRailPathSavedData.get(level).all()) {
                List<BlockPos> nodes = path.nodes();
                if (nodes.stream().anyMatch(pos -> !this.rails.containsKey(pos))) continue;
                CargoRailBlockEntity firstEntity = this.rails.get(path.startNode());
                SubLevel owner = subLevel(firstEntity);
                if (owner != null && !(owner instanceof ServerSubLevel)) continue;
                if (!sameSubLevel(subLevel(this.rails.get(path.endNode())), owner)) continue;
                ServerSubLevel main = owner instanceof ServerSubLevel serverSubLevel ? serverSubLevel : null;
                if (main != null && main.getUniqueId() == null) continue;
                RailGroup group = RailGroup.createPath(main, path, nodes);
                this.groups.add(group);
                this.groupsByPath.put(group.pathId, group);
                for (BlockPos node : nodes) {
                    this.groupsAtNode.computeIfAbsent(node, ignored -> new ArrayList<>()).add(group);
                    this.groupByRail.putIfAbsent(node, group);
                }
            }
            Set<UUID> livePaths = this.groupsByPath.keySet();
            this.poweredByPath.keySet().retainAll(livePaths);
            for (RailGroup group : this.groups) {
                BlockPos start = group.members.getFirst();
                BlockPos end = group.members.getLast();
                if (this.groupsAtNode.getOrDefault(start, List.of()).size() == 1) {
                    this.captureEndpoints.add(new RailEndpoint(group, start, group.minT));
                }
                if (!end.equals(start) && this.groupsAtNode.getOrDefault(end, List.of()).size() == 1) {
                    this.captureEndpoints.add(new RailEndpoint(group, end, group.maxT));
                }
            }
            this.reconcileConnections(level);
        }

        void synchronizeGroupPower(ServerLevel level, RailGroup group) {
            // POWERED is a property of an individual node. A path becomes
            // movable only when both of its endpoints are powered.
            for (BlockPos member : group.members) {
                CargoRailBlockEntity rail = this.rails.get(member);
                if (!isRail(rail)) continue;
                BlockState state = rail.getBlockState();
                boolean powered = level.hasNeighborSignal(member);
                if (state.getValue(CargoRailBlock.POWERED) != powered) {
                    level.setBlock(member, state.setValue(CargoRailBlock.POWERED, powered), Block.UPDATE_CLIENTS);
                }
            }
            boolean powered = group.members.size() == 2 && group.members.stream().allMatch(member -> {
                CargoRailBlockEntity rail = this.rails.get(member);
                return isRail(rail) && rail.getBlockState().getValue(CargoRailBlock.POWERED);
            });
            this.poweredByPath.put(group.pathId, powered);
        }

        void reconcileConnections(ServerLevel level) {
            long gameTime = level.getGameTime();
            List<BlockPos> release = new ArrayList<>();
            for (Map.Entry<BlockPos, RailConnection> entry : this.connections.entrySet()) {
                RailConnection connection = entry.getValue();
                RailGroup group = this.findHoldingGroup(level, connection);
                if (group == null) {
                    release.add(entry.getKey());
                } else {
                    connection.groupController = group.controller;
                    connection.railMemberPos = nearestMember(level, group, connection.interfacePos);
                }
            }
            for (BlockPos interfacePos : release) this.release(level, interfacePos, gameTime, null, false);
        }

        void restorePersistentAttachments(ServerLevel level, long gameTime) {
            if (!this.restoreQueueInitialized) {
                for (CargoRailAttachmentSavedData.Attachment attachment
                    : CargoRailAttachmentSavedData.get(level).all()) {
                    if (!this.connections.containsKey(attachment.interfacePos())) {
                        this.pendingRestores.putIfAbsent(attachment.interfacePos(),
                            new PendingRestore(attachment, gameTime, 0));
                    }
                }
                this.restoreQueueInitialized = true;
            }
            if (this.lastRestoreProcessTick == gameTime) return;
            this.lastRestoreProcessTick = gameTime;
            int budget = RESTORE_BUDGET_PER_TICK;
            for (PendingRestore pending : List.copyOf(this.pendingRestores.values())) {
                if (pending.nextAttemptTick > gameTime) continue;
                if (budget-- <= 0) break;
                RestoreResult result = this.restoreOne(level, pending.attachment);
                if (result == RestoreResult.SUCCESS) {
                    this.pendingRestores.remove(pending.attachment.interfacePos(), pending);
                } else if (result == RestoreResult.DROP) {
                    this.pendingRestores.remove(pending.attachment.interfacePos(), pending);
                    CargoRailAttachmentSavedData.get(level).removeInterface(pending.attachment.interfacePos());
                } else {
                    pending.attempts++;
                    pending.nextAttemptTick = gameTime + Math.min(RESTORE_MAX_BACKOFF,
                        1L << Math.min(pending.attempts, 7));
                }
            }
        }

        private RestoreResult restoreOne(ServerLevel level,
                                         CargoRailAttachmentSavedData.Attachment attachment) {
            if (this.connections.containsKey(attachment.interfacePos())) return RestoreResult.SUCCESS;
            RailGroup group = this.groupsByPath.get(attachment.pathId());
            CargoRailBlockEntity interfaceEntity = this.interfaces.get(attachment.interfacePos());
            if (group == null || !isInterface(interfaceEntity)) return RestoreResult.RETRY;
            if (group.axis != attachment.axis() || !group.mainId.equals(attachment.mainId())) {
                return RestoreResult.DROP;
            }
            if (!(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
                || cargo.getUniqueId() == null) return RestoreResult.RETRY;
            if (!cargo.getUniqueId().equals(attachment.cargoId())) return RestoreResult.DROP;
            RailConnection occupied = this.connectionByCargoId.get(cargo.getUniqueId());
            if (occupied != null) return occupied.interfacePos.equals(attachment.interfacePos())
                ? RestoreResult.SUCCESS : RestoreResult.RETRY;
            Projection projection = projectInterface(level, group, interfaceEntity);
            if (!withinHoldingRange(group, projection)
                || !interfaceAxisCompatible(level, interfaceEntity, projection)) return RestoreResult.RETRY;
            boolean powered = this.isGroupPowered(group);
            PhysicsConstraintHandle handle = powered
                ? createSlidingConstraint(level, group, cargo, projection)
                : createFixedConstraint(level, group, cargo, projection);
            if (handle == null) return RestoreResult.RETRY;
            RailConnection connection = new RailConnection(
                cargo, group.mainId, group.pathId, group.controller, attachment.railPos().immutable(),
                attachment.interfacePos().immutable(), powered
                    ? RailConnectionState.SLIDING_GENERIC : RailConnectionState.LOCKED_FIXED,
                handle, null);
            this.indexConnection(connection);
            this.persist(level, group, connection, projection.t);
            return RestoreResult.SUCCESS;
        }

        void validateConnections(ServerLevel level, RailGroup group, long gameTime) {
            List<BlockPos> release = new ArrayList<>();
            Map<BlockPos, RailConnection> pathConnections =
                this.connectionsByPath.getOrDefault(group.pathId, Map.of());
            for (Map.Entry<BlockPos, RailConnection> entry : List.copyOf(pathConnections.entrySet())) {
                RailConnection connection = entry.getValue();
                CargoRailBlockEntity interfaceEntity = this.interfaces.get(connection.interfacePos);
                if (!isInterface(interfaceEntity)
                    || !(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
                    || connection.cargo != cargo) {
                    release.add(entry.getKey());
                    continue;
                }
                Projection projection = projectInterface(level, group, interfaceEntity);
                if (connection.state == RailConnectionState.ALIGNING) {
                    if (connection.alignment == null || !withinHoldingRange(group, projection)) {
                        release.add(entry.getKey());
                        continue;
                    }
                    if (connection.handle != null && connection.handle.isValid()) connection.handle.remove();
                    connection.handle = connection.alignment.step(level, group, cargo);
                    if (connection.handle == null) {
                        release.add(entry.getKey());
                        continue;
                    }
                    if (connection.alignment.isDone()) {
                        connection.handle.remove();
                        projection = projectInterface(level, group, interfaceEntity);
                        if (!withinHoldingRange(group, projection)
                            || !interfaceAxisCompatible(level, interfaceEntity, projection)) {
                            release.add(entry.getKey());
                            continue;
                        }
                        boolean powered = this.isGroupPowered(group);
                        connection.handle = powered
                            ? createSlidingConstraint(level, group, cargo, projection)
                            : createFixedConstraint(level, group, cargo, projection);
                        if (connection.handle == null) {
                            release.add(entry.getKey());
                        } else {
                            connection.state = powered
                                ? RailConnectionState.SLIDING_GENERIC
                                : RailConnectionState.LOCKED_FIXED;
                            connection.alignment = null;
                            this.persist(level, group, connection, projection.t);
                        }
                    }
                    continue;
                }
                // Axis compatibility is an entry/restore condition. Once the
                // interface is constrained, the curve's rotating Generic frame
                // is authoritative and is expected to rotate the cargo with the
                // tangent. Rechecking the original 15-degree capture tolerance
                // here detached every cargo shortly after entering an arc.
                boolean powered = this.isGroupPowered(group);
                if (connection.handle == null || !connection.handle.isValid()) {
                    release.add(entry.getKey());
                    continue;
                }
                if (connection.state == RailConnectionState.LOCKED_FIXED) {
                    if (!powered) continue;
                    if (!withinHoldingRange(group, projection)) {
                        release.add(entry.getKey());
                    } else if (!this.switchToGeneric(level, connection, group, cargo, interfaceEntity, projection)) {
                        release.add(entry.getKey());
                    }
                    continue;
                }
                if (powered) {
                    RailTransition transition = this.findPathTransition(level, connection, group,
                        interfaceEntity, projection);
                    if (transition != null && this.switchPathGroup(level, connection, group,
                        transition.group(), transition.projection(), projection)) {
                        continue;
                    }
                }
                if (!withinHoldingRange(group, projection)) {
                    release.add(entry.getKey());
                } else if (!powered
                    && !this.switchToFixed(level, connection, group, cargo, interfaceEntity, projection)) {
                    release.add(entry.getKey());
                } else if (powered && Math.floorMod(gameTime, 20L) == 0L) {
                    this.persist(level, group, connection, projection.t);
                }
            }
            for (BlockPos interfacePos : release) {
                CargoRailBlockEntity endpoint = this.interfaces.get(interfacePos);
                Projection finalProjection = isInterface(endpoint) ? projectInterface(level, group, endpoint) : null;
                // A loaded endpoint that physically left the rail is a real detach.
                // Missing endpoints/invalid handles are treated as transient unloads.
                boolean realDetach = finalProjection != null && !withinHoldingRange(group, finalProjection);
                this.release(level, interfacePos, gameTime, group.id(), realDetach);
            }
        }

        private RailTransition findPathTransition(ServerLevel level, RailConnection connection,
                                                  RailGroup current,
                                                  CargoRailBlockEntity interfaceEntity,
                                                  Projection currentProjection) {
            double endpointDistance = Math.min(
                Math.abs(currentProjection.t - current.minT),
                Math.abs(current.maxT - currentProjection.t));
            if (endpointDistance > 1.5D) return null;

            RailTransition best = null;
            Set<RailGroup> candidates = Collections.newSetFromMap(new IdentityHashMap<>());
            for (BlockPos member : current.members) {
                candidates.addAll(this.groupsAtNode.getOrDefault(member, List.of()));
                for (Direction direction : Direction.values()) {
                    candidates.addAll(this.groupsAtNode.getOrDefault(member.relative(direction), List.of()));
                }
            }
            for (RailGroup candidate : candidates) {
                if (candidate == current
                    || !candidate.mainId.equals(connection.mainId)
                    || !groupsTouch(current, candidate)) continue;
                Projection candidateProjection = projectInterface(level, candidate, interfaceEntity);
                if (candidateProjection == null
                    || candidateProjection.t < candidate.minT - 0.05D
                    || candidateProjection.t > candidate.maxT + 0.05D
                    || candidateProjection.lateralDistance > MAX_LATERAL_HOLD_ERROR
                    || candidateProjection.lateralDistance + 0.02D >= currentProjection.lateralDistance) continue;
                if (best == null || candidateProjection.lateralDistance
                    < best.projection().lateralDistance) {
                    best = new RailTransition(candidate, candidateProjection);
                }
            }
            return best;
        }

        private boolean switchPathGroup(ServerLevel level, RailConnection connection,
                                        RailGroup current, RailGroup next,
                                        Projection nextProjection, Projection currentProjection) {
            PhysicsConstraintHandle previous = connection.handle;
            if (previous != null && previous.isValid()) previous.remove();
            GenericConstraintHandle nextHandle = createSlidingConstraint(level, next,
                connection.cargo, nextProjection);
            if (nextHandle != null) {
                UUID previousPath = connection.pathId;
                connection.handle = nextHandle;
                connection.pathId = next.pathId;
                connection.groupController = next.controller;
                connection.railMemberPos = nearestMember(level, next, connection.interfacePos);
                this.reindexConnectionPath(connection, previousPath);
                this.persist(level, next, connection, nextProjection.t);
                return true;
            }
            GenericConstraintHandle rollback = createSlidingConstraint(level, current,
                connection.cargo, currentProjection);
            connection.handle = rollback;
            return rollback != null;
        }

        private static boolean groupsTouch(RailGroup first, RailGroup second) {
            for (BlockPos firstMember : first.members) {
                for (BlockPos secondMember : second.members) {
                    if (firstMember.distManhattan(secondMember) <= 1) return true;
                }
            }
            return false;
        }

        void captureNearestInterfaces(ServerLevel level, long gameTime) {
            List<BlockPos> invalidInterfaces = this.interfaces.entrySet().stream()
                .filter(entry -> !isInterface(entry.getValue()))
                .map(Map.Entry::getKey)
                .toList();
            for (BlockPos invalid : invalidInterfaces) {
                this.interfaces.remove(invalid);
                this.removeInterfaceIndex(invalid);
            }
            Set<UUID> captured = new HashSet<>();
            int radius = Math.max(1,
                (int) Math.ceil(CAPTURE_ENDPOINT_RANGE / INTERFACE_INDEX_CELL_SIZE));
            for (RailEndpoint endpoint : this.captureEndpoints) {
                // captureEndpoints is rebuilt with the path graph, but paths can
                // be edited between scheduled searches.  Revalidate the endpoint
                // here so a stale entry can never turn an interior node into an
                // ingress point for one tick.
                if (!this.isOpenCaptureEndpoint(endpoint)) continue;
                PathHit endpointHit = endpoint.group.path.sample(endpoint.t);
                Vector3d endpointGlobal = projectGlobal(level, endpointHit.point);
                InterfaceCandidate best = null;
                Projection bestProjection = null;
                SpatialCell center = SpatialCell.of(endpointGlobal);
                for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) {
                    for (int z = -radius; z <= radius; z++) {
                        for (InterfaceCandidate candidate : this.interfacesByCell.getOrDefault(
                            center.offset(x, y, z), Map.of()).values()) {
                            // Spatial cells are only a broad phase.  Without this
                            // exact endpoint test, every interface in a neighbouring
                            // four-block cell can reach the path projection test and
                            // be captured away from the actual entrance.
                            Vector3d endpointOffset = new Vector3d(candidate.globalPosition)
                                .sub(endpointGlobal);
                            if (Math.abs(endpointOffset.x) > CAPTURE_ENDPOINT_RANGE
                                || Math.abs(endpointOffset.y) > CAPTURE_ENDPOINT_RANGE
                                || Math.abs(endpointOffset.z) > CAPTURE_ENDPOINT_RANGE) continue;
                            Cooldown cooldown = this.cooldowns.get(candidate.entity.getBlockPos());
                            if (cooldown != null && cooldown.untilTick <= gameTime) {
                                this.cooldowns.remove(candidate.entity.getBlockPos(), cooldown);
                                cooldown = null;
                            }
                            if (captured.contains(candidate.cargoId)
                                || candidate.cargoId.equals(endpoint.group.mainId)
                                || cooldown != null && cooldown.groupId.equals(endpoint.group.id())
                                || this.connections.containsKey(candidate.entity.getBlockPos())
                                || this.connectionByCargoId.containsKey(candidate.cargoId)) continue;
                            Projection projection = projectInterface(level, endpoint.group, candidate.entity);
                            if (projection == null
                                || Math.abs(projection.t - endpoint.t) > CAPTURE_ENDPOINT_RANGE
                                || projection.lateralDistance > CAPTURE_DISTANCE
                                || !interfaceAxisCompatible(level, candidate.entity, projection)
                                || !captureVelocitySafe(level, endpoint.group, candidate.cargo,
                                    candidate.entity, projection)) continue;
                            if (bestProjection == null
                                || projection.lateralDistance < bestProjection.lateralDistance) {
                                best = candidate;
                                bestProjection = projection;
                            }
                        }
                    }
                }
                if (best == null) continue;
                RailAlignment alignment = RailAlignment.create(level, endpoint.group, best.cargo,
                    best.entity, bestProjection);
                if (alignment == null) continue;
                RailConnection connection = new RailConnection(best.cargo, endpoint.group.mainId,
                    endpoint.group.pathId, endpoint.group.controller, endpoint.node,
                    best.entity.getBlockPos().immutable(), RailConnectionState.ALIGNING, null, alignment);
                this.indexConnection(connection);
                captured.add(best.cargoId);
            }
        }

        private boolean isOpenCaptureEndpoint(RailEndpoint endpoint) {
            RailGroup liveGroup = this.groupsByPath.get(endpoint.group.pathId);
            if (liveGroup != endpoint.group || endpoint.group.members.isEmpty()) return false;
            BlockPos start = endpoint.group.members.getFirst();
            BlockPos end = endpoint.group.members.getLast();
            boolean isStart = endpoint.node.equals(start)
                && Math.abs(endpoint.t - endpoint.group.minT) < 1.0E-6D;
            boolean isEnd = endpoint.node.equals(end)
                && Math.abs(endpoint.t - endpoint.group.maxT) < 1.0E-6D;
            if (!isStart && !isEnd) return false;
            List<RailGroup> incident = this.groupsAtNode.getOrDefault(endpoint.node, List.of());
            return incident.size() == 1 && incident.getFirst() == endpoint.group
                && isRail(this.rails.get(endpoint.node));
        }

        void updateInterfaceIndex(ServerLevel level, CargoRailBlockEntity interfaceEntity) {
            BlockPos pos = interfaceEntity.getBlockPos().immutable();
            if (!(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
                || cargo.getUniqueId() == null || !isInterface(interfaceEntity)) {
                this.removeInterfaceIndex(pos);
                return;
            }
            Vector3d global = projectGlobal(level, interfaceAnchorLocal(interfaceEntity));
            SpatialCell nextCell = SpatialCell.of(global);
            SpatialCell previousCell = this.cellByInterface.put(pos, nextCell);
            if (previousCell != null && !previousCell.equals(nextCell)) {
                Map<BlockPos, InterfaceCandidate> previous = this.interfacesByCell.get(previousCell);
                if (previous != null) {
                    previous.remove(pos);
                    if (previous.isEmpty()) this.interfacesByCell.remove(previousCell);
                }
            }
            this.interfacesByCell.computeIfAbsent(nextCell, ignored -> new HashMap<>())
                .put(pos, new InterfaceCandidate(interfaceEntity, cargo, cargo.getUniqueId(), global));
        }

        void removeInterfaceIndex(BlockPos interfacePos) {
            SpatialCell cell = this.cellByInterface.remove(interfacePos);
            if (cell == null) return;
            Map<BlockPos, InterfaceCandidate> indexed = this.interfacesByCell.get(cell);
            if (indexed == null) return;
            indexed.remove(interfacePos);
            if (indexed.isEmpty()) this.interfacesByCell.remove(cell);
        }

        boolean hasConnectionForCargo(ServerSubLevel cargo) {
            return cargo.getUniqueId() != null && this.connectionByCargoId.containsKey(cargo.getUniqueId());
        }

        private RailGroup findHoldingGroup(ServerLevel level, RailConnection connection) {
            RailGroup group = this.groupsByPath.get(connection.pathId);
            if (group == null || !group.mainId.equals(connection.mainId)) return null;
            CargoRailBlockEntity interfaceEntity = this.interfaces.get(connection.interfacePos);
            if (!isInterface(interfaceEntity)) return null;
            Projection projection = projectInterface(level, group, interfaceEntity);
            return withinHoldingRange(group, projection) ? group : null;
        }

        private void indexConnection(RailConnection connection) {
            RailConnection previous = this.connections.put(connection.interfacePos, connection);
            if (previous != null && previous != connection) this.unindexSecondary(previous);
            this.connectionsByPath.computeIfAbsent(connection.pathId, ignored -> new HashMap<>())
                .put(connection.interfacePos, connection);
            UUID cargoId = connection.cargo.getUniqueId();
            if (cargoId != null) this.connectionByCargoId.put(cargoId, connection);
        }

        private void unindexConnection(RailConnection connection) {
            this.connections.remove(connection.interfacePos, connection);
            this.unindexSecondary(connection);
        }

        private void unindexSecondary(RailConnection connection) {
            Map<BlockPos, RailConnection> byPath = this.connectionsByPath.get(connection.pathId);
            if (byPath != null) {
                byPath.remove(connection.interfacePos, connection);
                if (byPath.isEmpty()) this.connectionsByPath.remove(connection.pathId, byPath);
            }
            UUID cargoId = connection.cargo.getUniqueId();
            if (cargoId != null) this.connectionByCargoId.remove(cargoId, connection);
        }

        private void reindexConnectionPath(RailConnection connection, UUID previousPath) {
            Map<BlockPos, RailConnection> previous = this.connectionsByPath.get(previousPath);
            if (previous != null) {
                previous.remove(connection.interfacePos, connection);
                if (previous.isEmpty()) this.connectionsByPath.remove(previousPath, previous);
            }
            this.connectionsByPath.computeIfAbsent(connection.pathId, ignored -> new HashMap<>())
                .put(connection.interfacePos, connection);
        }

        void expediteRestore(BlockPos interfacePos) {
            PendingRestore pending = this.pendingRestores.get(interfacePos);
            if (pending != null) pending.nextAttemptTick = 0L;
        }

        void expediteAllRestores() {
            for (PendingRestore pending : this.pendingRestores.values()) pending.nextAttemptTick = 0L;
        }

        boolean switchToFixed(ServerLevel level, RailConnection connection, RailGroup group,
                              ServerSubLevel cargo, CargoRailBlockEntity interfaceEntity,
                              Projection projection) {
            PhysicsConstraintHandle previous = connection.handle;
            if (previous != null && previous.isValid()) previous.remove();
            FixedConstraintHandle fixed = createFixedConstraint(level, group, cargo, projection);
            if (fixed != null) {
                connection.handle = fixed;
                connection.state = RailConnectionState.LOCKED_FIXED;
                this.persist(level, group, connection, projection.t);
                return true;
            }
            Projection rollbackProjection = projectInterface(level, group, interfaceEntity);
            GenericConstraintHandle rollback = withinHoldingRange(group, rollbackProjection)
                ? createSlidingConstraint(level, group, cargo, rollbackProjection)
                : null;
            connection.handle = rollback;
            connection.state = RailConnectionState.SLIDING_GENERIC;
            return rollback != null;
        }

        boolean switchToGeneric(ServerLevel level, RailConnection connection, RailGroup group,
                                ServerSubLevel cargo, CargoRailBlockEntity interfaceEntity,
                                Projection projection) {
            PhysicsConstraintHandle previous = connection.handle;
            if (previous != null && previous.isValid()) previous.remove();
            GenericConstraintHandle generic = createSlidingConstraint(level, group, cargo, projection);
            if (generic != null) {
                connection.handle = generic;
                connection.state = RailConnectionState.SLIDING_GENERIC;
                this.persist(level, group, connection, projection.t);
                return true;
            }
            Projection rollbackProjection = projectInterface(level, group, interfaceEntity);
            FixedConstraintHandle rollback = rollbackProjection == null
                ? null
                : createFixedConstraint(level, group, cargo, rollbackProjection);
            connection.handle = rollback;
            connection.state = RailConnectionState.LOCKED_FIXED;
            return rollback != null;
        }

        boolean isGroupPowered(RailGroup group) {
            return this.poweredByPath.getOrDefault(group.pathId, false);
        }

        void releaseByInterface(ServerLevel level, BlockPos interfacePos, long gameTime,
                                boolean removePersistent) {
            if (this.connections.containsKey(interfacePos)) {
                this.release(level, interfacePos, gameTime, null, removePersistent);
            }
        }

        void persistBeforeInterfaceUnload(ServerLevel level, BlockPos interfacePos) {
            RailConnection connection = this.connections.get(interfacePos);
            CargoRailBlockEntity interfaceEntity = this.interfaces.get(interfacePos);
            if (connection == null || !isInterface(interfaceEntity)) return;
            RailGroup group = this.groupsByPath.get(connection.pathId);
            if (group == null) return;
            Projection projection = projectInterface(level, group, interfaceEntity);
            if (projection != null && withinHoldingRange(group, projection)) {
                this.persist(level, group, connection, projection.t);
            }
        }

        void release(ServerLevel level, BlockPos interfacePos, long gameTime, RailGroupId groupId,
                     boolean removePersistent) {
            RailConnection connection = this.connections.get(interfacePos);
            if (connection != null) this.unindexConnection(connection);
            if (connection != null && connection.handle != null && connection.handle.isValid()) {
                connection.handle.remove();
            }
            if (connection != null) this.restoreRailCenterOfMass(connection);
            if (removePersistent && level != null) {
                CargoRailAttachmentSavedData.get(level).removeInterface(interfacePos);
                this.pendingRestores.remove(interfacePos);
            } else if (!removePersistent && level != null) {
                CargoRailAttachmentSavedData.Attachment attachment =
                    CargoRailAttachmentSavedData.get(level).find(interfacePos);
                if (attachment != null) {
                    this.pendingRestores.put(interfacePos.immutable(),
                        new PendingRestore(attachment, gameTime + 1L, 0));
                }
            }
            if (connection == null) return;
            if (groupId != null) {
                this.cooldowns.put(interfacePos.immutable(), new Cooldown(groupId, gameTime + RECAPTURE_COOLDOWN));
            }
        }

        void persist(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT) {
            if (projectionT == null || !Double.isFinite(projectionT)
                || connection.cargo.getUniqueId() == null) return;
            connection.railMemberPos = nearestMember(level, group, connection.interfacePos);
            CargoRailAttachmentSavedData.get(level).put(new CargoRailAttachmentSavedData.Attachment(
                connection.cargo.getUniqueId(), group.mainId, group.pathId, connection.interfacePos,
                connection.railMemberPos, group.axis
            ));
            this.pendingRestores.remove(connection.interfacePos);
        }

        void applySlidingDamping(ServerLevel level) {
            PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
            for (RailConnection connection : this.connections.values()) {
                if (connection.state == RailConnectionState.ALIGNING
                    || connection.handle == null
                    || !connection.handle.isValid()
                    || connection.cargo.isRemoved()) {
                    if (connection.state != RailConnectionState.ALIGNING) {
                        this.restoreRailCenterOfMass(connection);
                    }
                    continue;
                }

                RailGroup group = this.findHoldingGroup(level, connection);
                CargoRailBlockEntity interfaceEntity = this.interfaces.get(connection.interfacePos);
                if (group == null || !group.mainId.equals(connection.mainId)
                    || !isInterface(interfaceEntity)
                    || subLevel(interfaceEntity) != connection.cargo) {
                    this.restoreRailCenterOfMass(connection);
                    continue;
                }

                Projection projection = projectInterface(level, group, interfaceEntity);
                if (projection == null || !withinHoldingRange(group, projection)) {
                    this.restoreRailCenterOfMass(connection);
                    continue;
                }
                if (this.applyRailCenterOfMass(level, connection, projection)) {
                    projection = projectInterface(level, group, interfaceEntity);
                    if (projection == null) continue;
                }
                if (connection.state != RailConnectionState.SLIDING_GENERIC) continue;
                updateSlidingFrame(connection, group, projection);
                Vec3 railLocal = toVec3(projection.railAnchorLocal);
                Vec3 cargoLocal = toVec3(projection.interfaceLocal);
                Vec3 railVelocity = group.main == null
                    ? Vec3.ZERO
                    : Sable.HELPER.getVelocity(level, group.main, railLocal);
                Vec3 cargoVelocity = Sable.HELPER.getVelocity(level, connection.cargo, cargoLocal);
                Vector3d relativeVelocity = new Vector3d(
                    cargoVelocity.x - railVelocity.x,
                    cargoVelocity.y - railVelocity.y,
                    cargoVelocity.z - railVelocity.z
                );
                double axialSpeed = relativeVelocity.dot(projection.globalAxis);
                double correctionSpeed = Math.abs(axialSpeed) <= RAIL_DAMPING_STOP_THRESHOLD
                    ? -axialSpeed
                    : -axialSpeed * (1.0D - RAIL_DAMPING_RETAINED_VELOCITY);
                if (Math.abs(correctionSpeed) < 1.0E-8D) continue;

                pipeline.addLinearAndAngularVelocity(
                    connection.cargo,
                    new Vector3d(projection.globalAxis).mul(correctionSpeed),
                    new Vector3d()
                );
                pipeline.wakeUp(connection.cargo);
            }
        }

        /**
         * While attached to a rail, make the interface anchor the rigid body's
         * temporary virtual COM. Sable's merged tracker performs
         * the required pose compensation when the new COM is uploaded, so the
         * structure does not jump in world space. Mass and inertia are left
         * untouched to avoid accumulating parallel-axis errors.
         *
         * @return true when the COM changed and callers should re-project.
         */
        private boolean applyRailCenterOfMass(ServerLevel level, RailConnection connection,
                                              Projection projection) {
            UUID rootId = connection.cargo.getUniqueId();
            if (rootId == null) {
                // A SubLevel without a stable identity cannot safely own a COM override:
                // it could neither be indexed nor restored after reload.
                return this.restoreRailCenterOfMass(connection);
            }
            Map<UUID, ServerSubLevel> desiredBodies = new HashMap<>();
            desiredBodies.put(rootId, connection.cargo);
            // Deliberately query exactly once from the slider root. Neighbours
            // are not expanded, so A -> B -> C maintains B but never C.
            for (ServerSubLevel neighbor : CargoFixedConstraintIndex.directNeighbors(level, rootId)) {
                UUID neighborId = neighbor.getUniqueId();
                if (neighborId != null && !neighborId.equals(rootId)
                    && !neighborId.equals(connection.mainId)) {
                    desiredBodies.put(neighborId, neighbor);
                }
            }

            for (UUID staleId : new ArrayList<>(connection.massOverrides.keySet())) {
                if (!desiredBodies.containsKey(staleId)) {
                    restoreRailCenterOfMass(connection, staleId,
                        connection.massOverrides.get(staleId));
                }
            }

            boolean rootChanged = false;
            for (Map.Entry<UUID, ServerSubLevel> entry : desiredBodies.entrySet()) {
                ServerSubLevel body = entry.getValue();
                Vector3d target = entry.getKey().equals(rootId)
                    ? new Vector3d(projection.interfaceLocal)
                    : body.logicalPose().transformPositionInverse(
                        new Vector3d(projection.interfaceGlobal), new Vector3d());
                boolean changed = applyRailCenterOfMass(connection, entry.getKey(), body, target);
                if (entry.getKey().equals(rootId)) rootChanged = changed;
            }
            return rootChanged;
        }

        private boolean applyRailCenterOfMass(RailConnection connection, UUID bodyId,
                                              ServerSubLevel body, Vector3d target) {
            RailMassOverride override = connection.massOverrides.computeIfAbsent(bodyId,
                ignored -> new RailMassOverride(body));
            try {
                if (!target.isFinite() || !hasLivePhysicsBody(body)) return false;
                MassTracker live = body.getSelfMassTracker();
                MassTrackerAccessor tracker = (MassTrackerAccessor) (Object) live;
                boolean naturalStateChanged = !override.applied || !sameMassState(override, live);
                if (naturalStateChanged) {
                    MassTracker natural = rebuildNaturalMassTracker(body);
                    if (natural.getCenterOfMass() == null) return false;
                    copyMassState(natural, tracker);
                }
                Vector3d current = tracker.cargoverse$getCenterOfMass();
                if (current == null || !current.isFinite()) return false;
                if (!naturalStateChanged && current.distanceSquared(target) <= 1.0E-12D) return false;
                tracker.cargoverse$setCenterOfMass(target);
                body.updateMergedMassData(0.0F);
                override.applied = true;
                override.body = body;
                rememberAppliedMassState(override, live);
                return true;
            } catch (RuntimeException exception) {
                override.applied = true;
                warnCenterOfMass(connection,
                    "[CargoRail] Failed to apply temporary rail center of mass", exception);
                return false;
            }
        }

        private boolean restoreRailCenterOfMass(RailConnection connection) {
            boolean restored = false;
            for (UUID bodyId : new ArrayList<>(connection.massOverrides.keySet())) {
                restored |= restoreRailCenterOfMass(connection, bodyId,
                    connection.massOverrides.get(bodyId));
            }
            return restored;
        }

        private boolean restoreRailCenterOfMass(RailConnection connection, UUID bodyId,
                                                RailMassOverride override) {
            if (override == null || !override.applied) {
                connection.massOverrides.remove(bodyId);
                return false;
            }
            try {
                ServerSubLevel body = override.body;
                MassTrackerAccessor tracker = (MassTrackerAccessor) (Object) body.getSelfMassTracker();
                copyMassState(rebuildNaturalMassTracker(body), tracker);
                if (hasLivePhysicsBody(body)) body.updateMergedMassData(0.0F);
                connection.massOverrides.remove(bodyId);
                return true;
            } catch (RuntimeException exception) {
                warnCenterOfMass(connection,
                    "[CargoRail] Failed to restore rail center of mass", exception);
                return false;
            }
        }

        private static void warnCenterOfMass(RailConnection connection, String message,
                                             RuntimeException exception) {
            long now = System.nanoTime();
            if (now < connection.nextCenterWarningNanos) return;
            connection.nextCenterWarningNanos = now + 10_000_000_000L;
            VsKubeBridgeMod.LOGGER.warn(message, exception);
        }

        private static MassTracker rebuildNaturalMassTracker(ServerSubLevel cargo) {
            return MassTracker.build(new LevelAccelerator(cargo.getLevel()), cargo.getPlot().getBoundingBox());
        }

        private static boolean hasLivePhysicsBody(ServerSubLevel cargo) {
            if (cargo == null || cargo.isRemoved() || cargo.getLevel() == null) return false;
            try {
                var physicsSystem = SubLevelContainer.getContainer(cargo.getLevel()).physicsSystem();
                var handle = physicsSystem.getPhysicsHandle(cargo);
                return handle != null && handle.isValid();
            } catch (RuntimeException ignored) {
                return false;
            }
        }

        private static void copyMassState(MassTracker source, MassTrackerAccessor target) {
            target.cargoverse$setMass(source.getMass());
            target.cargoverse$setInverseMass(source.getInverseMass());
            target.cargoverse$setInertiaTensor(new Matrix3d(source.getInertiaTensor()));
            target.cargoverse$setInverseInertiaTensor(new Matrix3d(source.getInverseInertiaTensor()));
            target.cargoverse$setCenterOfMass(source.getCenterOfMass() == null
                ? null : new Vector3d(source.getCenterOfMass()));
        }

        private static boolean sameMassState(RailMassOverride override, MassTracker tracker) {
            return Double.doubleToLongBits(override.appliedMass) == Double.doubleToLongBits(tracker.getMass())
                && override.appliedInertiaTensor != null
                && matrixEquals(override.appliedInertiaTensor, tracker.getInertiaTensor(), 1.0E-8D);
        }

        private static void rememberAppliedMassState(RailMassOverride override, MassTracker tracker) {
            override.appliedMass = tracker.getMass();
            override.appliedInertiaTensor = new Matrix3d(tracker.getInertiaTensor());
        }

        private static boolean matrixEquals(Matrix3d left, org.joml.Matrix3dc right, double epsilon) {
            return Math.abs(left.m00() - right.m00()) <= epsilon
                && Math.abs(left.m01() - right.m01()) <= epsilon
                && Math.abs(left.m02() - right.m02()) <= epsilon
                && Math.abs(left.m10() - right.m10()) <= epsilon
                && Math.abs(left.m11() - right.m11()) <= epsilon
                && Math.abs(left.m12() - right.m12()) <= epsilon
                && Math.abs(left.m20() - right.m20()) <= epsilon
                && Math.abs(left.m21() - right.m21()) <= epsilon
                && Math.abs(left.m22() - right.m22()) <= epsilon;
        }

        private void updateSlidingFrame(RailConnection connection, RailGroup group, Projection projection) {
            if (group.path == null || !(connection.handle instanceof GenericConstraintHandle generic)) return;
            Quaterniond railFrame = frameForAxes(projection.axisLocal, projection.normalLocal);
            // Both frames are rebuilt from authoritative geometry, never from
            // the previous rigid-body orientation. This prevents a small
            // solver error from becoming the baseline of the next bend.
            generic.setFrame1(new Vector3d(projection.railAnchorLocal), railFrame);
            generic.setFrame2(new Vector3d(projection.interfaceLocal),
                interfaceFrame(projection.interfaceFacing, projection.interfaceAxisSign));
        }
    }

    private static Projection projectionAtSample(ServerLevel level, RailGroup group,
                                                 CargoRailBlockEntity interfaceEntity,
                                                 PathHit sample, double interfaceAxisSign) {
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        Vector3d closestGlobal = projectGlobal(level, sample.point);
        Vector3d globalAxis = projectGlobal(level, new Vector3d(sample.point).add(sample.tangent))
            .sub(closestGlobal).normalize();
        return new Projection(sample.distanceAlong, 0.0D, projectGlobal(level, group.originLocal),
            globalAxis, interfaceLocal, new Vector3d(closestGlobal), new Vector3d(closestGlobal),
            new Vector3d(sample.point), new Vector3d(sample.tangent), new Vector3d(sample.normal),
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign);
    }

    private static GenericConstraintHandle createSlidingConstraint(ServerLevel level,
                                                                   RailGroup group,
                                                                   ServerSubLevel cargo,
                                                                   Projection projection) {
        Vector3d railAnchor = new Vector3d(projection.railAnchorLocal);
        Vector3d interfaceAnchor = new Vector3d(projection.interfaceLocal);
        Quaterniond railFrame = frameForAxes(projection.axisLocal, projection.normalLocal);
        Quaterniond cargoFrame = interfaceFrame(projection.interfaceFacing, projection.interfaceAxisSign);
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        try {
            return pipeline.addConstraint(
                group.main,
                cargo,
                new GenericConstraintConfiguration(
                    railAnchor,
                    interfaceAnchor,
                    railFrame,
                    cargoFrame,
                    EnumSet.copyOf(SLIDING_LOCKS)
                )
            );
        } catch (RuntimeException exception) {
            VsKubeBridgeMod.LOGGER.warn("[CargoRail] Failed to create Generic rail constraint", exception);
            return null;
        }
    }

    private static FixedConstraintHandle createFixedConstraint(ServerLevel level,
                                                               RailGroup group,
                                                               ServerSubLevel cargo,
                                                               Projection projection) {
        Vector3d mainAnchor = group.main == null
            ? new Vector3d(projection.interfaceGlobal)
            : group.main.logicalPose().transformPositionInverse(projection.interfaceGlobal, new Vector3d());
        Vector3d cargoAnchor = new Vector3d(projection.interfaceLocal);
        Quaterniond relativeOrientation = inverseMainOrientation(group)
            .mul(cargo.logicalPose().orientation());
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        try {
            return pipeline.addConstraint(
                group.main,
                cargo,
                new FixedConstraintConfiguration(mainAnchor, cargoAnchor, relativeOrientation)
            );
        } catch (RuntimeException exception) {
            VsKubeBridgeMod.LOGGER.warn("[CargoRail] Failed to create Fixed rail constraint", exception);
            return null;
        }
    }

    private static boolean withinHoldingRange(RailGroup group, Projection projection) {
        return projection != null
            && projection.t >= group.minT - DETACH_MARGIN
            && projection.t <= group.maxT + DETACH_MARGIN
            && projection.lateralDistance <= MAX_LATERAL_HOLD_ERROR;
    }

    private static boolean captureVelocitySafe(ServerLevel level,
                                               RailGroup group,
                                               ServerSubLevel cargo,
                                               CargoRailBlockEntity interfaceEntity,
                                               Projection projection) {
        Vec3 railLocal = toVec3(projection.railAnchorLocal);
        Vec3 interfaceLocal = toVec3(projection.interfaceLocal);
        Vec3 railVelocity = group.main == null
            ? Vec3.ZERO
            : Sable.HELPER.getVelocity(level, group.main, railLocal);
        Vec3 cargoVelocity = Sable.HELPER.getVelocity(level, cargo, interfaceLocal);
        if (railVelocity.distanceTo(cargoVelocity) > MAX_CAPTURE_RELATIVE_SPEED) return false;
        Vector3d railAngularVelocity = group.main == null
            ? new Vector3d()
            : new Vector3d(group.main.latestAngularVelocity);
        return railAngularVelocity
            .sub(cargo.latestAngularVelocity)
            .length() <= MAX_CAPTURE_RELATIVE_ANGULAR_SPEED;
    }

    private static Projection projectInterface(ServerLevel level,
                                               RailGroup group,
                                               CargoRailBlockEntity interfaceEntity) {
        if (group.path != null) return projectInterfaceToPath(level, group, interfaceEntity);
        Vector3d globalOrigin = projectGlobal(level, group.originLocal);
        Vector3d globalAxisEnd = projectGlobal(level, new Vector3d(group.originLocal).add(group.axisLocal));
        Vector3d globalAxis = globalAxisEnd.sub(globalOrigin, new Vector3d());
        if (globalAxis.lengthSquared() < 1.0E-8D) return null;
        globalAxis.normalize();
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        // The piston head (FACING) is the sole active surface. This only selects
        // the positional anchor; capture deliberately applies no angle or
        // orientation compatibility checks at this stage.
        Vector3d interfaceGlobal = projectGlobal(level, interfaceLocal);
        double t = new Vector3d(interfaceGlobal).sub(globalOrigin).dot(globalAxis);
        Vector3d closest = new Vector3d(globalOrigin).fma(t, globalAxis);
        Vector3d railAnchorLocal = new Vector3d(group.originLocal).fma(t, group.axisLocal);
        return new Projection(t, closest.distance(interfaceGlobal), globalOrigin, globalAxis,
            interfaceLocal, interfaceGlobal, closest, railAnchorLocal, new Vector3d(group.axisLocal),
            new Vector3d(0.0D, 1.0D, 0.0D),
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign(level, interfaceEntity, globalAxis));
    }

    private static Projection projectInterfaceToPath(ServerLevel level, RailGroup group,
                                                      CargoRailBlockEntity interfaceEntity) {
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        Vector3d interfaceGlobal = projectGlobal(level, interfaceLocal);
        Vector3d mainLocal = group.main == null ? new Vector3d(interfaceGlobal)
            : group.main.logicalPose().transformPositionInverse(interfaceGlobal, new Vector3d());
        PathHit hit = group.path.project(mainLocal);
        Vector3d closestGlobal = projectGlobal(level, hit.point);
        Vector3d globalAxisEnd = projectGlobal(level, new Vector3d(hit.point).add(hit.tangent));
        Vector3d globalAxis = globalAxisEnd.sub(closestGlobal, new Vector3d()).normalize();
        Vector3d globalNormalEnd = projectGlobal(level, new Vector3d(hit.point).add(hit.normal));
        Vector3d globalNormal = globalNormalEnd.sub(closestGlobal, new Vector3d()).normalize();
        return new Projection(hit.distanceAlong, closestGlobal.distance(interfaceGlobal),
            projectGlobal(level, group.originLocal), globalAxis, interfaceLocal, interfaceGlobal,
            closestGlobal, hit.point, hit.tangent, hit.normal,
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign(level, interfaceEntity, globalAxis));
    }

    private static Quaterniond frameForAxes(Vector3d axis, Vector3d normal) {
        Vector3d x = new Vector3d(axis).normalize();
        Vector3d y = projectedOntoPlane(new Vector3d(normal), x);
        if (y.lengthSquared() < 1.0E-8D) y.set(0.0D, 0.0D, 1.0D);
        y.normalize();
        return frameFromXY(x, y);
    }

    /**
     * Deterministic interface-local constraint frame. X is always the model's
     * S/N axis (optionally reversed to preserve the unsigned rail direction),
     * Y is opposite the active U face, and Z is therefore the E/W axis. This
     * frame depends only on block state, never on accumulated rigid-body pose.
     */
    private static Quaterniond interfaceFrame(Direction facing, double axisSign) {
        Vector3d x = interfaceReferenceLocal(facing).mul(axisSign < 0.0D ? -1.0D : 1.0D);
        Vector3d y = new Vector3d(-facing.getStepX(), -facing.getStepY(), -facing.getStepZ());
        return frameFromXY(x, y);
    }

    /** Builds a right-handed frame directly, including the exact -Y case. */
    private static Quaterniond frameFromXY(Vector3d xAxis, Vector3d yAxis) {
        Vector3d x = new Vector3d(xAxis).normalize();
        Vector3d y = projectedOntoPlane(new Vector3d(yAxis), x).normalize();
        Vector3d z = new Vector3d(x).cross(y).normalize();
        // Recompute Y to eliminate accumulated non-orthogonality while keeping
        // X x Y = Z. Columns are the local basis expressed in parent space.
        y.set(new Vector3d(z).cross(x)).normalize();
        Matrix3d basis = new Matrix3d();
        basis.setColumn(0, x); basis.setColumn(1, y); basis.setColumn(2, z);
        return new Quaterniond().setFromNormalized(basis).normalize();
    }

    private static double interfaceAxisSign(ServerLevel level,
                                            CargoRailBlockEntity interfaceEntity,
                                            Vector3d globalRailAxis) {
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        Vector3d sn = globalDirection(level, center(interfaceEntity.getBlockPos()),
            interfaceReferenceLocal(facing));
        return sn != null && sn.dot(globalRailAxis) < 0.0D ? -1.0D : 1.0D;
    }

    private static Vector3d interfaceAnchorLocal(CargoRailBlockEntity interfaceEntity) {
        Vector3d center = center(interfaceEntity.getBlockPos());
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        return center.fma(0.5D,
            new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ()));
    }

    private static BlockPos nearestMember(ServerLevel level, RailGroup group, BlockPos interfacePos) {
        Vec3 interfaceGlobal = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(interfacePos));
        return group.members.stream()
            .min((first, second) -> Double.compare(
                Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(first)).distanceToSqr(interfaceGlobal),
                Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(second)).distanceToSqr(interfaceGlobal)
            ))
            .orElse(group.controller);
    }

    private static Vector3d projectGlobal(ServerLevel level, Vector3d local) {
        // Keep all rail geometry on the same proven conversion path used by
        // freight magnets and docking connectors. The JOML overload has
        // different destination semantics and must not be used as a positional
        // transform here.
        Vec3 projected = Sable.HELPER.projectOutOfSubLevel(level, toVec3(local));
        return new Vector3d(projected.x, projected.y, projected.z);
    }

    private static Quaterniond mainOrientation(RailGroup group) {
        return group.main == null
            ? new Quaterniond()
            : new Quaterniond(group.main.logicalPose().orientation());
    }

    private static Quaterniond inverseMainOrientation(RailGroup group) {
        return mainOrientation(group).invert();
    }

    private static SubLevel subLevel(CargoRailBlockEntity blockEntity) {
        return blockEntity == null || blockEntity.getLevel() == null
            ? null
            : Sable.HELPER.getContaining(blockEntity.getLevel(), blockEntity.getBlockPos());
    }

    private static boolean isCompatibleRail(CargoRailBlockEntity blockEntity,
                                            Direction.Axis axis,
                                            SubLevel owner) {
        return isRail(blockEntity)
            && blockEntity.getBlockState().getValue(CargoRailBlock.AXIS) == axis
            && sameSubLevel(subLevel(blockEntity), owner);
    }

    private static boolean isRail(CargoRailBlockEntity blockEntity) {
        return blockEntity != null
            && !blockEntity.isRemoved()
            && blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
    }

    private static boolean isInterface(CargoRailBlockEntity blockEntity) {
        return blockEntity != null
            && !blockEntity.isRemoved()
            && blockEntity.getBlockState().getBlock() instanceof CargoRailInterfaceBlock;
    }

    private static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == second) return true;
        if (first == null || second == null) return false;
        return first.getUniqueId() != null && first.getUniqueId().equals(second.getUniqueId());
    }

    private static Direction[] axisDirections(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Direction[]{Direction.WEST, Direction.EAST};
            case Y -> new Direction[]{Direction.DOWN, Direction.UP};
            case Z -> new Direction[]{Direction.NORTH, Direction.SOUTH};
        };
    }

    private static Vector3d axisVector(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Vector3d(1.0D, 0.0D, 0.0D);
            case Y -> new Vector3d(0.0D, 1.0D, 0.0D);
            case Z -> new Vector3d(0.0D, 0.0D, 1.0D);
        };
    }

    private static Vector3d center(BlockPos pos) {
        return new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    private static Vector3d railAxisOrigin(BlockPos pos, Direction.Axis axis) {
        return axis == Direction.Axis.Y
            ? center(pos)
            : new Vector3d(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
    }

    private static Vec3 toVec3(Vector3d vector) {
        return new Vec3(vector.x, vector.y, vector.z);
    }

    private static Vector3d projectedOntoPlane(Vector3d vector, Vector3d normal) {
        return vector.sub(new Vector3d(normal).mul(vector.dot(normal)));
    }

    private static Vector3d interfaceReferenceLocal(Direction facing) {
        // FACING is the model's U normal. This perpendicular reference is its
        // S/N axis after applying the same six-way block-state transform.
        Direction reference = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        return new Vector3d(reference.getStepX(), reference.getStepY(), reference.getStepZ());
    }

    private static boolean interfaceAxisCompatible(ServerLevel level,
                                                   CargoRailBlockEntity interfaceEntity,
                                                   Projection projection) {
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        Vector3d snAxis = globalDirection(level, center(interfaceEntity.getBlockPos()),
            interfaceReferenceLocal(facing));
        if (snAxis == null) return false;
        return Math.abs(snAxis.dot(projection.globalAxis)) >= MIN_INTERFACE_RAIL_AXIS_DOT;
    }

    private static Vector3d globalDirection(ServerLevel level, Vector3d localOrigin, Vector3d localDirection) {
        Vector3d start = projectGlobal(level, localOrigin);
        Vector3d end = projectGlobal(level, new Vector3d(localOrigin).add(localDirection));
        Vector3d result = end.sub(start, new Vector3d());
        return result.lengthSquared() < 1.0E-8D ? null : result.normalize();
    }

    /** Short-lived Fixed constraints that move the captured interface onto the rail before locking/sliding. */
    private static final class RailAlignment {
        private final double railT;
        private final Vector3d railAnchorLocal;
        private final Vector3d interfaceLocal;
        private final Vector3d initialRelativePosition;
        private final Quaterniond initialRelativeOrientation;
        private final Quaterniond targetRelativeOrientation;
        private int ticksRemaining = ALIGNMENT_TICKS;

        private RailAlignment(double railT, Vector3d railAnchorLocal,
                              Vector3d interfaceLocal,
                              Vector3d initialRelativePosition,
                              Quaterniond initialRelativeOrientation,
                              Quaterniond targetRelativeOrientation) {
            this.railT = railT;
            this.railAnchorLocal = railAnchorLocal;
            this.interfaceLocal = interfaceLocal;
            this.initialRelativePosition = initialRelativePosition;
            this.initialRelativeOrientation = initialRelativeOrientation;
            this.targetRelativeOrientation = targetRelativeOrientation;
        }

        static RailAlignment create(ServerLevel level,
                                    RailGroup group,
                                    ServerSubLevel cargo,
                                    CargoRailBlockEntity interfaceEntity,
                                    Projection projection) {
            Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
            Quaterniond initialOrientation = inverseMainOrientation(group)
                .mul(cargo.logicalPose().orientation());
            // The exact target body pose follows directly from the same two
            // local frames subsequently handed to Generic. This is valid for
            // every mounting plane and avoids composing world-space corrective
            // rotations with sub-level-local rotations.
            Quaterniond railFrame = frameForAxes(projection.axisLocal, projection.normalLocal);
            Quaterniond cargoFrame = interfaceFrame(facing, projection.interfaceAxisSign);
            Quaterniond targetOrientation = new Quaterniond(railFrame)
                .mul(new Quaterniond(cargoFrame).invert()).normalize();

            // FixedConstraint anchors are body-local. Convert the initial
            // world-space separation into cargo-local coordinates before it is
            // used to make the first alignment step position-preserving.
            Vector3d initialPosition = new Vector3d(projection.closestGlobal)
                .sub(projection.interfaceGlobal);
            new Quaterniond(cargo.logicalPose().orientation()).invert().transform(initialPosition);
            return new RailAlignment(projection.t, new Vector3d(projection.railAnchorLocal),
                new Vector3d(projection.interfaceLocal), initialPosition,
                initialOrientation, targetOrientation);
        }

        PhysicsConstraintHandle step(ServerLevel level, RailGroup group, ServerSubLevel cargo) {
            double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
            double rotationProgress = Math.max(0.0D, Math.min(1.0D, progress * 2.0D));
            Vector3d railAnchor = new Vector3d(this.railAnchorLocal);
            Vector3d cargoAnchor = new Vector3d(this.interfaceLocal)
                .fma(1.0D - progress, this.initialRelativePosition);
            Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
                .slerp(this.targetRelativeOrientation, rotationProgress);
            try {
                PhysicsConstraintHandle handle = SubLevelContainer.getContainer(level).physicsSystem().getPipeline()
                    .addConstraint(group.main, cargo,
                        new FixedConstraintConfiguration(railAnchor, cargoAnchor, relativeOrientation));
                this.ticksRemaining--;
                return handle;
            } catch (RuntimeException exception) {
                VsKubeBridgeMod.LOGGER.warn("[CargoRail] Failed to create alignment constraint", exception);
                return null;
            }
        }

        boolean isDone() {
            return this.ticksRemaining <= 0;
        }
    }

    private static final class RailConnection {
        final ServerSubLevel cargo;
        final UUID mainId;
        UUID pathId;
        BlockPos groupController;
        BlockPos railMemberPos;
        final BlockPos interfacePos;
        RailConnectionState state;
        PhysicsConstraintHandle handle;
        RailAlignment alignment;
        final Map<UUID, RailMassOverride> massOverrides = new HashMap<>();
        long nextCenterWarningNanos;

        RailConnection(ServerSubLevel cargo, UUID mainId, UUID pathId, BlockPos groupController, BlockPos railMemberPos,
                       BlockPos interfacePos, RailConnectionState state,
                       PhysicsConstraintHandle handle, RailAlignment alignment) {
            this.cargo = cargo;
            this.mainId = mainId;
            this.pathId = pathId;
            this.groupController = groupController;
            this.railMemberPos = railMemberPos;
            this.interfacePos = interfacePos;
            this.state = state;
            this.handle = handle;
            this.alignment = alignment;
        }
    }

    private static final class RailMassOverride {
        ServerSubLevel body;
        boolean applied;
        double appliedMass;
        Matrix3d appliedInertiaTensor;

        RailMassOverride(ServerSubLevel body) {
            this.body = body;
        }
    }

    private enum RailConnectionState {
        ALIGNING,
        SLIDING_GENERIC,
        LOCKED_FIXED
    }

    private record Cooldown(RailGroupId groupId, long untilTick) {
    }

    private record Projection(double t,
                              double lateralDistance,
                              Vector3d globalOrigin,
                              Vector3d globalAxis,
                              Vector3d interfaceLocal,
                              Vector3d interfaceGlobal,
                              Vector3d closestGlobal,
                              Vector3d railAnchorLocal,
                              Vector3d axisLocal,
                              Vector3d normalLocal,
                              Direction interfaceFacing,
                              double interfaceAxisSign) {
    }

    private record RailGroupId(UUID mainId, UUID pathId) {
    }

    /** A capture point exists only at a path end whose node has one connected path. */
    private record RailEndpoint(RailGroup group, BlockPos node, double t) {
    }

    private record InterfaceCandidate(CargoRailBlockEntity entity,
                                      ServerSubLevel cargo,
                                      UUID cargoId,
                                      Vector3d globalPosition) {
    }

    /** Coarse world-space cell used only for endpoint capture candidates. */
    private record SpatialCell(int x, int y, int z) {
        static SpatialCell of(Vector3d position) {
            return new SpatialCell(
                Mth.floor(position.x / INTERFACE_INDEX_CELL_SIZE),
                Mth.floor(position.y / INTERFACE_INDEX_CELL_SIZE),
                Mth.floor(position.z / INTERFACE_INDEX_CELL_SIZE)
            );
        }

        SpatialCell offset(int dx, int dy, int dz) {
            return new SpatialCell(this.x + dx, this.y + dy, this.z + dz);
        }
    }

    private enum RestoreResult {
        SUCCESS,
        RETRY,
        DROP
    }

    private static final class PendingRestore {
        final CargoRailAttachmentSavedData.Attachment attachment;
        long nextAttemptTick;
        int attempts;

        private PendingRestore(CargoRailAttachmentSavedData.Attachment attachment,
                               long nextAttemptTick,
                               int attempts) {
            this.attachment = attachment;
            this.nextAttemptTick = nextAttemptTick;
            this.attempts = attempts;
        }
    }

    private static final class RailGroup {
        final ServerSubLevel main;
        final UUID mainId;
        final UUID pathId;
        final Direction.Axis axis;
        final Vector3d axisLocal;
        final Vector3d originLocal;
        final double minT;
        final double maxT;
        final List<BlockPos> members;
        final BlockPos controller;
        final PathGeometry path;

        private RailGroup(ServerSubLevel main, UUID pathId, Direction.Axis axis, Vector3d axisLocal,
                          Vector3d originLocal, double minT, double maxT,
                          List<BlockPos> members, BlockPos controller,
                          PathGeometry path) {
            this.main = main;
            this.mainId = main == null ? STATIC_WORLD_ID : main.getUniqueId();
            this.pathId = pathId;
            this.axis = axis;
            this.axisLocal = axisLocal;
            this.originLocal = originLocal;
            this.minT = minT;
            this.maxT = maxT;
            this.members = List.copyOf(members);
            this.controller = controller;
            this.path = path;
        }

        static RailGroup create(ServerSubLevel main, Direction.Axis axis, List<BlockPos> members) {
            BlockPos controller = members.stream().min(BlockPos::compareTo).orElseThrow();
            Vector3d axisLocal = axisVector(axis);
            Vector3d origin = railAxisOrigin(controller, axis);
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (BlockPos member : members) {
                double t = new Vector3d(center(member)).sub(origin).dot(axisLocal);
                min = Math.min(min, t - 0.5D);
                max = Math.max(max, t + 0.5D);
            }
            return new RailGroup(main, UUID.randomUUID(), axis, axisLocal, origin, min, max, members, controller, null);
        }

        static RailGroup createPath(ServerSubLevel main, CargoRailPathSavedData.Path stored,
                                    List<BlockPos> ownedMembers) {
            BlockPos controller = ownedMembers.stream().min(BlockPos::compareTo).orElseThrow();
            PathGeometry path = PathGeometry.create(stored);
            Vector3d startAxis = new Vector3d(path.startTangent);
            Direction.Axis axis = dominantAxis(startAxis);
            return new RailGroup(main, stored.id(), axis, startAxis, new Vector3d(path.start), 0.0D,
                path.totalLength, ownedMembers, controller, path);
        }

        RailGroupId id() {
            return new RailGroupId(this.mainId, this.pathId);
        }
    }

    private static Direction.Axis dominantAxis(Vector3d vector) {
        double x=Math.abs(vector.x), y=Math.abs(vector.y), z=Math.abs(vector.z);
        return x >= y && x >= z ? Direction.Axis.X : y >= z ? Direction.Axis.Y : Direction.Axis.Z;
    }

    /** One continuous 3D line-arc-line centerline with a single cumulative distance parameter. */
    private static final class PathGeometry {
        final Vector3d start, entry, exit, end, center;
        final Vector3d startNormal, endNormal, radialStart, radialEnd, startTangent;
        final double radius, firstLength, arcLength, lastLength, totalLength;

        private PathGeometry(CargoRailPathSavedData.Path path) {
            start=vector(path.startPoint()); entry=vector(path.entry()); exit=vector(path.exit());
            end=vector(path.endPoint()); center=vector(path.center());
            startNormal=directionVector(path.startFace());
            radialStart=new Vector3d(entry).sub(center); radialEnd=new Vector3d(exit).sub(center);
            radius=path.curved()?radialStart.length():0.0D;
            firstLength=start.distance(entry); arcLength=path.curved()?radius*Math.PI*0.5D:0.0D;
            lastLength=exit.distance(end);
            totalLength=path.curved()?firstLength+arcLength+lastLength:start.distance(end);
            startTangent=firstLength>1.0E-8D?new Vector3d(entry).sub(start).normalize()
                : path.curved()?new Vector3d(radialEnd).normalize():new Vector3d(end).sub(start).normalize();
            if (path.curved()) {
                endNormal=directionVector(path.endFace());
            } else {
                endNormal=directionVector(path.endFace());
            }
        }
        static PathGeometry create(CargoRailPathSavedData.Path path){return new PathGeometry(path);}

        boolean curved(){return radius>=1.0E-8D;}
        double arcStart(){return firstLength;}
        double arcEnd(){return firstLength+arcLength;}
        boolean isArcDistance(double distance){return curved()&&distance>arcStart()+1.0E-5D&&distance<arcEnd()-1.0E-5D;}

        PathHit sample(double distance) {
            double d=Math.max(0.0D,Math.min(totalLength,distance));
            if(!curved())return sampleLine(start,end,d,0,startNormal,endNormal);
            if(d<firstLength&&firstLength>1.0E-8D)return sampleLine(start,entry,d,0,startNormal,startNormal);
            if(d<=firstLength+arcLength){
                double angle=(d-firstLength)/radius;
                double progress=angle/(Math.PI*.5D);
                Vector3d point=new Vector3d(center).fma(Math.cos(angle),radialStart).fma(Math.sin(angle),radialEnd);
                Vector3d tangent=new Vector3d(radialStart).mul(-Math.sin(angle)).fma(Math.cos(angle),radialEnd).normalize();
                Vector3d normal=slerpNormal(startNormal,endNormal,progress,tangent);
                return new PathHit(d,physicalPoint(point,normal),tangent,normal,0.0D);
            }
            return sampleLine(exit,end,d-(firstLength+arcLength),firstLength+arcLength,endNormal,endNormal);
        }

        private static PathHit sampleLine(Vector3d from,Vector3d to,double distance,double offset,
                                          Vector3d fromNormal,Vector3d toNormal){
            Vector3d delta=new Vector3d(to).sub(from);double length=delta.length();
            if(length<1.0E-8D){
                Vector3d normal=new Vector3d(fromNormal).normalize();
                return new PathHit(offset,physicalPoint(from,normal),new Vector3d(1,0,0),normal,0.0D);
            }
            double local=Math.max(0.0D,Math.min(length,distance));
            Vector3d tangent=delta.div(length,new Vector3d());
            Vector3d normal=slerpNormal(fromNormal,toNormal,local/length,tangent);
            return new PathHit(offset+local,physicalPoint(new Vector3d(from).fma(local,tangent),normal),tangent,normal,0.0D);
        }

        PathHit project(Vector3d point) {
            if(radius<1.0E-8D)return projectLine(point,start,end,0,startNormal,endNormal);
            PathHit best=firstLength>1.0E-8D?projectLine(point,start,entry,0,startNormal,startNormal):null;
            Vector3d u=new Vector3d(radialStart).normalize(), v=new Vector3d(radialEnd).normalize();
            Vector3d delta=new Vector3d(point).sub(center);
            double angle=Math.max(0,Math.min(Math.PI*.5,Math.atan2(delta.dot(v),delta.dot(u))));
            double progress=angle/(Math.PI*.5);
            Vector3d arcPoint=new Vector3d(center).fma(Math.cos(angle),radialStart).fma(Math.sin(angle),radialEnd);
            Vector3d tangent=new Vector3d(radialStart).mul(-Math.sin(angle)).fma(Math.cos(angle),radialEnd).normalize();
            Vector3d normal=slerpNormal(startNormal,endNormal,progress,tangent);
            Vector3d physicalArcPoint=physicalPoint(arcPoint,normal);
            best=nearer(best,new PathHit(firstLength+angle*radius,physicalArcPoint,tangent,normal,physicalArcPoint.distanceSquared(point)));
            if(lastLength>1.0E-8D)best=nearer(best,projectLine(point,exit,end,firstLength+arcLength,endNormal,endNormal));
            return best;
        }
        private static PathHit projectLine(Vector3d point,Vector3d from,Vector3d to,double offset,
                                           Vector3d fromNormal,Vector3d toNormal){
            Vector3d delta=new Vector3d(to).sub(from);double length=delta.length();
            if(length<1.0E-8D){
                Vector3d normal=new Vector3d(fromNormal).normalize();
                Vector3d physical=physicalPoint(from,normal);
                return new PathHit(offset,physical,new Vector3d(1,0,0),normal,physical.distanceSquared(point));
            }
            Vector3d tangent=delta.div(length,new Vector3d());double distance=Math.max(0,Math.min(length,new Vector3d(point).sub(from).dot(tangent)));
            Vector3d projected=new Vector3d(from).fma(distance,tangent);
            Vector3d normal=slerpNormal(fromNormal,toNormal,distance/length,tangent);
            Vector3d physical=physicalPoint(projected,normal);
            return new PathHit(offset+distance,physical,tangent,normal,physical.distanceSquared(point));
        }
        private static Vector3d physicalPoint(Vector3d modelPoint,Vector3d normal){
            return new Vector3d(modelPoint).fma(-PHYSICS_RAIL_NORMAL_OFFSET,normal);
        }
        private static Vector3d slerpNormal(Vector3d from,Vector3d to,double t,Vector3d tangent){
            Vector3d n=new Vector3d(from).mul(1-t).fma(t,to);
            n.sub(new Vector3d(tangent).mul(n.dot(tangent)));
            if(n.lengthSquared()<1.0E-8D)n.set(from);
            return n.normalize();
        }
        private static PathHit nearer(PathHit a,PathHit b){return a==null||b.distanceSquared<a.distanceSquared?b:a;}
        private static Vector3d vector(Vec3 v){return new Vector3d(v.x,v.y,v.z);}
        private static Vector3d directionVector(Direction d){return new Vector3d(d.getStepX(),d.getStepY(),d.getStepZ());}
    }

    private record PathHit(double distanceAlong, Vector3d point, Vector3d tangent,
                           Vector3d normal, double distanceSquared) {}

    private record RailTransition(RailGroup group, Projection projection) {}
}
