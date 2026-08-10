package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.MAX_LATERAL_HOLD_ERROR;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createFixedConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createSlidingConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAxisCompatible;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isRail;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.nearestMember;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.withinHoldingRange;

/** Owns one level's rail groups, attachments, persistence, and motion state. */
final class CargoRailLevelRuntime implements CargoRailGroupContext, CargoRailMotionContext,
    CargoRailAttachmentRestoreContext, CargoRailCaptureContext {
    private final Map<BlockPos, CargoRailBlockEntity> rails = new HashMap<>();
    private final Map<BlockPos, CargoRailBlockEntity> interfaces = new HashMap<>();
    private final CargoRailConnectionIndex<RailConnection> connectionIndex = new CargoRailConnectionIndex<>();
    private final Map<BlockPos, RailConnection> connections = this.connectionIndex.byInterface();
    private final CargoRailInterfaceIndex interfaceIndex = new CargoRailInterfaceIndex();
    private final CargoRailTopologyRuntime topologyRuntime = new CargoRailTopologyRuntime();
    private final CargoRailMotionController motionController = new CargoRailMotionController(this);
    private final CargoRailGroupController groupController = new CargoRailGroupController(this);
    private final CargoRailAttachmentRestorer attachmentRestorer = new CargoRailAttachmentRestorer(this);
    private final CargoRailCaptureService captureService = new CargoRailCaptureService(this, this.interfaceIndex);

    void register(ServerLevel level, CargoRailBlockEntity blockEntity) {
        boolean rail = blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
        Map<BlockPos, CargoRailBlockEntity> target = rail ? this.rails : this.interfaces;
        if (target.putIfAbsent(blockEntity.getBlockPos().immutable(), blockEntity) == null && rail) {
            List<CargoRailPathSavedData.Path> adjacent =
                CargoRailPathSavedData.get(level).pathsAtNode(blockEntity.getBlockPos());
            blockEntity.synchronizePaths(adjacent);
            this.addTopologyPaths(adjacent);
            this.markTopologyDirty(blockEntity.getBlockPos());
        } else if (!rail) {
            this.interfaceIndex.update(level, blockEntity);
            this.attachmentRestorer.expedite(blockEntity.getBlockPos());
        }
    }

    void unregister(ServerLevel level, CargoRailBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        if (this.rails.remove(pos, blockEntity)) this.markTopologyDirty(pos);
        if (this.interfaces.get(pos) == blockEntity) {
            this.persistBeforeInterfaceUnload(level, pos);
            this.interfaces.remove(pos, blockEntity);
            this.interfaceIndex.remove(pos);
            this.releaseByInterface(level, pos, level.getGameTime(), false);
        }
    }

    public CargoRailTopologyRuntime.Update pollTopology(ServerLevel level) {
        return this.topologyRuntime.poll(() -> CargoRailPathSavedData.get(level).all());
    }

    public void pruneInvalidRails() { this.rails.entrySet().removeIf(entry -> !isRail(entry.getValue())); }
    public boolean hasRail(BlockPos pos) { return this.rails.containsKey(pos); }
    public CargoRailBlockEntity railAt(BlockPos pos) { return this.rails.get(pos); }
    public CargoRailBlockEntity interfaceAt(BlockPos pos) { return this.interfaces.get(pos); }
    public RailConnection connectionAt(BlockPos interfacePos) { return this.connections.get(interfacePos); }
    public List<RailConnection> connectionSnapshot() { return List.copyOf(this.connections.values()); }
    public Map<BlockPos, RailConnection> connectionMapSnapshot() { return Map.copyOf(this.connections); }
    public Map<BlockPos, RailConnection> connectionsForPath(UUID pathId) {
        return Map.copyOf(this.connectionIndex.forPath(pathId));
    }
    public RailConnection connectionForCargo(UUID cargoId) { return this.connectionIndex.forCargo(cargoId); }
    Set<BlockPos> connectionPositionsForPath(UUID pathId) {
        return Set.copyOf(this.connectionIndex.forPath(pathId).keySet());
    }
    boolean beginCaptureTick(long gameTime) {
        return this.captureService.beginTick(gameTime);
    }

    void markTopologyDirty(BlockPos node) {
        this.topologyRuntime.markDirty(node);
    }

    void markTopologyDirty(Iterable<BlockPos> nodes) {
        this.topologyRuntime.markDirty(nodes);
    }

    void addTopologyPaths(Iterable<CargoRailPathSavedData.Path> paths) {
        this.topologyRuntime.addPaths(paths);
    }

    void removeTopologyPaths(Iterable<CargoRailPathSavedData.Path> paths) {
        this.topologyRuntime.removePaths(paths);
    }

    void ensureGroups(ServerLevel level) {
        this.groupController.ensureGroups(level);
    }

    void synchronizeGroupPower(ServerLevel level, RailGroup group) {
        this.groupController.synchronizeGroupPower(level, group);
    }

    List<RailGroup> groupsAt(BlockPos node) {
        return this.groupController.groupsAt(node);
    }

    boolean beginGroupTick(RailGroup group, long gameTime) {
        return this.groupController.beginGroupTick(group, gameTime);
    }

    public RailGroup groupForPath(UUID pathId) {
        return this.groupController.groupForPath(pathId);
    }

    int groupCount() {
        return this.groupController.groupCount();
    }

    int captureEndpointCount() {
        return this.groupController.captureEndpointCount();
    }

    void restorePersistentAttachments(ServerLevel level, long gameTime) {
        this.attachmentRestorer.process(level, gameTime);
    }

    void validateConnections(ServerLevel level, RailGroup group, long gameTime) {
        List<BlockPos> release = new ArrayList<>();
        Map<BlockPos, RailConnection> pathConnections =
            this.connectionIndex.forPath(group.pathId);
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
                        this.persist(level, group, connection, projection.t());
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
                this.persist(level, group, connection, projection.t());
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
            Math.abs(currentProjection.t() - current.minT),
            Math.abs(current.maxT - currentProjection.t()));
        if (endpointDistance > 1.5D) return null;

        RailTransition best = null;
        Set<RailGroup> candidates = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos member : current.members) {
            candidates.addAll(this.groupController.groupsAt(member));
            for (Direction direction : Direction.values()) {
                candidates.addAll(this.groupController.groupsAt(member.relative(direction)));
            }
        }
        for (RailGroup candidate : candidates) {
            if (candidate == current
                || !candidate.mainId.equals(connection.mainId)
                || !groupsTouch(current, candidate)) continue;
            Projection candidateProjection = projectInterface(level, candidate, interfaceEntity);
            if (candidateProjection == null
                || candidateProjection.t() < candidate.minT - 0.05D
                || candidateProjection.t() > candidate.maxT + 0.05D
                || candidateProjection.lateralDistance() > MAX_LATERAL_HOLD_ERROR
                || candidateProjection.lateralDistance() + 0.02D >= currentProjection.lateralDistance()) continue;
            if (best == null || candidateProjection.lateralDistance()
                < best.projection().lateralDistance()) {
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
            this.persist(level, next, connection, nextProjection.t());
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
        this.captureService.capture(level, gameTime);
    }

    public boolean isOpenCaptureEndpoint(RailEndpoint endpoint) {
        RailGroup liveGroup = this.groupController.groupForPath(endpoint.group().pathId);
        if (liveGroup != endpoint.group() || endpoint.group().members.isEmpty()) return false;
        BlockPos start = endpoint.group().members.getFirst();
        BlockPos end = endpoint.group().members.getLast();
        boolean isStart = endpoint.node().equals(start)
            && Math.abs(endpoint.t() - endpoint.group().minT) < 1.0E-6D;
        boolean isEnd = endpoint.node().equals(end)
            && Math.abs(endpoint.t() - endpoint.group().maxT) < 1.0E-6D;
        if (!isStart && !isEnd) return false;
        List<RailGroup> incident = this.groupController.groupsAt(endpoint.node());
        return incident.size() == 1 && incident.getFirst() == endpoint.group()
            && isRail(this.rails.get(endpoint.node()));
    }

    void updateInterfaceIndex(ServerLevel level, CargoRailBlockEntity interfaceEntity) {
        this.interfaceIndex.update(level, interfaceEntity);
    }

    void removeInterfaceIndex(BlockPos interfacePos) {
        this.interfaceIndex.remove(interfacePos);
    }

    public Map<BlockPos, CargoRailBlockEntity> interfaceSnapshot() {
        return Map.copyOf(this.interfaces);
    }

    public void removeInvalidInterface(BlockPos pos) {
        this.interfaces.remove(pos);
        this.interfaceIndex.remove(pos);
    }

    public List<RailEndpoint> captureEndpoints() {
        return this.groupController.captureEndpoints();
    }

    boolean hasConnectionForCargo(ServerSubLevel cargo) {
        return this.connectionIndex.containsCargo(cargo.getUniqueId());
    }

    public RailGroup findHoldingGroup(ServerLevel level, RailConnection connection) {
        RailGroup group = this.groupController.groupForPath(connection.pathId);
        if (group == null || !group.mainId.equals(connection.mainId)) return null;
        CargoRailBlockEntity interfaceEntity = this.interfaces.get(connection.interfacePos);
        if (!isInterface(interfaceEntity)) return null;
        Projection projection = projectInterface(level, group, interfaceEntity);
        return withinHoldingRange(group, projection) ? group : null;
    }

    private void indexConnection(RailConnection connection) {
        RailConnection previous = this.connections.get(connection.interfacePos);
        if (previous != null && previous != connection) this.unindexConnection(previous);
        UUID cargoId = connection.cargo.getUniqueId();
        this.connectionIndex.put(connection.interfacePos, connection.pathId, cargoId, connection);
    }

    public void indexRestoredConnection(RailConnection connection) {
        this.indexConnection(connection);
    }

    public void indexCapturedConnection(RailConnection connection) {
        this.indexConnection(connection);
    }

    private void unindexConnection(RailConnection connection) {
        UUID cargoId = connection.cargo.getUniqueId();
        this.connectionIndex.remove(connection.interfacePos, connection.pathId, cargoId, connection);
    }

    private void reindexConnectionPath(RailConnection connection, UUID previousPath) {
        this.connectionIndex.movePath(connection.interfacePos, previousPath,
            connection.pathId, connection);
    }

    void expediteRestore(BlockPos interfacePos) {
        this.attachmentRestorer.expedite(interfacePos);
    }

    void expediteAllRestores() {
        this.attachmentRestorer.expediteAll();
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
            this.persist(level, group, connection, projection.t());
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
            this.persist(level, group, connection, projection.t());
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

    public boolean isGroupPowered(RailGroup group) {
        return this.groupController.isPowered(group);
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
        RailGroup group = this.groupController.groupForPath(connection.pathId);
        if (group == null) return;
        Projection projection = projectInterface(level, group, interfaceEntity);
        if (projection != null && withinHoldingRange(group, projection)) {
            this.persist(level, group, connection, projection.t());
        }
    }

    public void release(ServerLevel level, BlockPos interfacePos, long gameTime, RailGroupId groupId,
                        boolean removePersistent) {
        RailConnection connection = this.connections.get(interfacePos);
        if (connection != null) this.unindexConnection(connection);
        if (connection != null && connection.handle != null && connection.handle.isValid()) {
            connection.handle.remove();
        }
        if (connection != null) this.motionController.restoreRailCenterOfMass(connection);
        if (removePersistent && level != null) {
            CargoRailAttachmentSavedData.get(level).removeInterface(interfacePos);
            this.attachmentRestorer.remove(interfacePos);
        } else if (!removePersistent && level != null) {
            CargoRailAttachmentSavedData.Attachment attachment =
                CargoRailAttachmentSavedData.get(level).find(interfacePos);
            if (attachment != null) {
                this.attachmentRestorer.enqueue(interfacePos, attachment, gameTime + 1L);
            }
        }
        if (connection == null) return;
        if (groupId != null) {
            this.captureService.addCooldown(interfacePos, groupId, gameTime);
        }
    }

    public void persist(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT) {
        if (projectionT == null || !Double.isFinite(projectionT)
            || connection.cargo.getUniqueId() == null) return;
        connection.railMemberPos = nearestMember(level, group, connection.interfacePos);
        CargoRailAttachmentSavedData.get(level).put(new CargoRailAttachmentSavedData.Attachment(
            connection.cargo.getUniqueId(), group.mainId, group.pathId, connection.interfacePos,
            connection.railMemberPos, group.axis
        ));
        this.attachmentRestorer.remove(connection.interfacePos);
    }

    void applySlidingDamping(ServerLevel level) {
        this.motionController.applySlidingDamping(level);
    }
}
