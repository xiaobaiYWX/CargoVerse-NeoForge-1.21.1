package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.CAPTURE_DISTANCE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.CAPTURE_ENDPOINT_RANGE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.INTERFACE_INDEX_CELL_SIZE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.MAX_LATERAL_HOLD_ERROR;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.RECAPTURE_COOLDOWN;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.RESTORE_BUDGET_PER_TICK;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.RESTORE_MAX_BACKOFF;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.captureVelocitySafe;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createFixedConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createSlidingConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAnchorLocal;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAxisCompatible;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isRail;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.nearestMember;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectGlobal;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.withinHoldingRange;

/** Owns one level's rail groups, attachments, persistence, and motion state. */
final class CargoRailLevelRuntime implements CargoRailGroupContext, CargoRailMotionContext {
    private final Map<BlockPos, CargoRailBlockEntity> rails = new HashMap<>();
    private final Map<BlockPos, CargoRailBlockEntity> interfaces = new HashMap<>();
    private final CargoRailConnectionIndex<RailConnection> connectionIndex = new CargoRailConnectionIndex<>();
    private final Map<BlockPos, RailConnection> connections = this.connectionIndex.byInterface();
    private final CargoRailRestoreQueue<CargoRailAttachmentSavedData.Attachment> restoreQueue = new CargoRailRestoreQueue<>();
    private final Map<SpatialCell, Map<BlockPos, InterfaceCandidate>> interfacesByCell = new HashMap<>();
    private final Map<BlockPos, SpatialCell> cellByInterface = new HashMap<>();
    private final Map<BlockPos, Cooldown> cooldowns = new HashMap<>();
    private final CargoRailTopologyRuntime topologyRuntime = new CargoRailTopologyRuntime();
    private final CargoRailMotionController motionController = new CargoRailMotionController(this);
    private final CargoRailGroupController groupController = new CargoRailGroupController(this);
    private boolean restoreQueueInitialized;
    private long lastRestoreProcessTick = Long.MIN_VALUE;
    private long lastCaptureTick = Long.MIN_VALUE;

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
            this.updateInterfaceIndex(level, blockEntity);
            this.expediteRestore(blockEntity.getBlockPos());
        }
    }

    void unregister(ServerLevel level, CargoRailBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        if (this.rails.remove(pos, blockEntity)) this.markTopologyDirty(pos);
        if (this.interfaces.get(pos) == blockEntity) {
            this.persistBeforeInterfaceUnload(level, pos);
            this.interfaces.remove(pos, blockEntity);
            this.removeInterfaceIndex(pos);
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
    public List<RailConnection> connectionSnapshot() { return List.copyOf(this.connections.values()); }
    public Map<BlockPos, RailConnection> connectionMapSnapshot() { return Map.copyOf(this.connections); }
    public Map<BlockPos, RailConnection> connectionsForPath(UUID pathId) {
        return Map.copyOf(this.connectionIndex.forPath(pathId));
    }
    RailConnection connectionForCargo(UUID cargoId) { return this.connectionIndex.forCargo(cargoId); }
    Set<BlockPos> connectionPositionsForPath(UUID pathId) {
        return Set.copyOf(this.connectionIndex.forPath(pathId).keySet());
    }
    boolean beginCaptureTick(long gameTime) {
        if (this.lastCaptureTick == gameTime) return false;
        this.lastCaptureTick = gameTime;
        return true;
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

    RailGroup groupForPath(UUID pathId) {
        return this.groupController.groupForPath(pathId);
    }

    int groupCount() {
        return this.groupController.groupCount();
    }

    int captureEndpointCount() {
        return this.groupController.captureEndpointCount();
    }

    void restorePersistentAttachments(ServerLevel level, long gameTime) {
        if (!this.restoreQueueInitialized) {
            for (CargoRailAttachmentSavedData.Attachment attachment
                : CargoRailAttachmentSavedData.get(level).all()) {
                if (!this.connections.containsKey(attachment.interfacePos())) {
                    this.restoreQueue.enqueue(attachment.interfacePos(), attachment, gameTime);
                }
            }
            this.restoreQueueInitialized = true;
        }
        if (this.lastRestoreProcessTick == gameTime) return;
        this.lastRestoreProcessTick = gameTime;
        int budget = RESTORE_BUDGET_PER_TICK;
        for (Map.Entry<BlockPos, CargoRailRestoreQueue.Entry<CargoRailAttachmentSavedData.Attachment>> queued
            : this.restoreQueue.snapshot()) {
            CargoRailRestoreQueue.Entry<CargoRailAttachmentSavedData.Attachment> pending = queued.getValue();
            if (pending.nextAttemptTick > gameTime) continue;
            if (budget-- <= 0) break;
            RestoreResult result = this.restoreOne(level, pending.value);
            if (result == RestoreResult.SUCCESS) {
                this.restoreQueue.remove(queued.getKey(), pending);
            } else if (result == RestoreResult.DROP) {
                this.restoreQueue.remove(queued.getKey(), pending);
                CargoRailAttachmentSavedData.get(level).removeInterface(pending.value.interfacePos());
            } else {
                pending.backoff(gameTime, RESTORE_MAX_BACKOFF);
            }
        }
    }

    private RestoreResult restoreOne(ServerLevel level,
                                     CargoRailAttachmentSavedData.Attachment attachment) {
        if (this.connections.containsKey(attachment.interfacePos())) return RestoreResult.SUCCESS;
        RailGroup group = this.groupController.groupForPath(attachment.pathId());
        CargoRailBlockEntity interfaceEntity = this.interfaces.get(attachment.interfacePos());
        if (group == null || !isInterface(interfaceEntity)) return RestoreResult.RETRY;
        if (group.axis != attachment.axis() || !group.mainId.equals(attachment.mainId())) {
            return RestoreResult.DROP;
        }
        if (!(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
            || cargo.getUniqueId() == null) return RestoreResult.RETRY;
        if (!cargo.getUniqueId().equals(attachment.cargoId())) return RestoreResult.DROP;
        RailConnection occupied = this.connectionIndex.forCargo(cargo.getUniqueId());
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
        this.persist(level, group, connection, projection.t());
        return RestoreResult.SUCCESS;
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
        for (RailEndpoint endpoint : this.groupController.captureEndpoints()) {
            // captureEndpoints is rebuilt with the path graph, but paths can
            // be edited between scheduled searches.  Revalidate the endpoint
            // here so a stale entry can never turn an interior node into an
            // ingress point for one tick.
            if (!this.isOpenCaptureEndpoint(endpoint)) continue;
            CargoRailPathGeometry.Hit endpointHit = endpoint.group().path.sample(endpoint.t());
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
                        Vector3d endpointOffset = new Vector3d(candidate.globalPosition())
                            .sub(endpointGlobal);
                        if (Math.abs(endpointOffset.x) > CAPTURE_ENDPOINT_RANGE
                            || Math.abs(endpointOffset.y) > CAPTURE_ENDPOINT_RANGE
                            || Math.abs(endpointOffset.z) > CAPTURE_ENDPOINT_RANGE) continue;
                        Cooldown cooldown = this.cooldowns.get(candidate.entity().getBlockPos());
                        if (cooldown != null && cooldown.untilTick() <= gameTime) {
                            this.cooldowns.remove(candidate.entity().getBlockPos(), cooldown);
                            cooldown = null;
                        }
                        if (captured.contains(candidate.cargoId())
                            || candidate.cargoId().equals(endpoint.group().mainId)
                            || cooldown != null && cooldown.groupId().equals(endpoint.group().id())
                            || this.connections.containsKey(candidate.entity().getBlockPos())
                            || this.connectionIndex.containsCargo(candidate.cargoId())) continue;
                        Projection projection = projectInterface(level, endpoint.group(), candidate.entity());
                        if (projection == null
                            || Math.abs(projection.t() - endpoint.t()) > CAPTURE_ENDPOINT_RANGE
                            || projection.lateralDistance() > CAPTURE_DISTANCE
                            || !interfaceAxisCompatible(level, candidate.entity(), projection)
                            || !captureVelocitySafe(level, endpoint.group(), candidate.cargo(),
                                candidate.entity(), projection)) continue;
                        if (bestProjection == null
                            || projection.lateralDistance() < bestProjection.lateralDistance()) {
                            best = candidate;
                            bestProjection = projection;
                        }
                    }
                }
            }
            if (best == null) continue;
            CargoRailAlignment alignment = CargoRailAlignment.create(endpoint.group(), best.cargo(),
                best.entity(), bestProjection);
            if (alignment == null) continue;
            RailConnection connection = new RailConnection(best.cargo(), endpoint.group().mainId,
                endpoint.group().pathId, endpoint.group().controller, endpoint.node(),
                best.entity().getBlockPos().immutable(), RailConnectionState.ALIGNING, null, alignment);
            this.indexConnection(connection);
            captured.add(best.cargoId());
        }
    }

    private boolean isOpenCaptureEndpoint(RailEndpoint endpoint) {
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

    private void unindexConnection(RailConnection connection) {
        UUID cargoId = connection.cargo.getUniqueId();
        this.connectionIndex.remove(connection.interfacePos, connection.pathId, cargoId, connection);
    }

    private void reindexConnectionPath(RailConnection connection, UUID previousPath) {
        this.connectionIndex.movePath(connection.interfacePos, previousPath,
            connection.pathId, connection);
    }

    void expediteRestore(BlockPos interfacePos) {
        this.restoreQueue.expedite(interfacePos);
    }

    void expediteAllRestores() {
        this.restoreQueue.expediteAll();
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

    boolean isGroupPowered(RailGroup group) {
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
            this.restoreQueue.remove(interfacePos);
        } else if (!removePersistent && level != null) {
            CargoRailAttachmentSavedData.Attachment attachment =
                CargoRailAttachmentSavedData.get(level).find(interfacePos);
            if (attachment != null) {
                this.restoreQueue.enqueue(interfacePos, attachment, gameTime + 1L);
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
        this.restoreQueue.remove(connection.interfacePos);
    }

    void applySlidingDamping(ServerLevel level) {
        this.motionController.applySlidingDamping(level);
    }
}
