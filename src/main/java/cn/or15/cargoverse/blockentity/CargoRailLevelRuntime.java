package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isRail;

/** Coordinates one level's rail topology and focused domain services. */
final class CargoRailLevelRuntime implements CargoRailGroupContext, CargoRailMotionContext,
    CargoRailAttachmentRestoreContext, CargoRailCaptureContext, CargoRailConnectionContext,
    CargoRailTransitionContext {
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
    private final CargoRailTransitionService transitionService = new CargoRailTransitionService(this);
    private final CargoRailConnectionLifecycle connectionLifecycle =
        new CargoRailConnectionLifecycle(this, this.transitionService);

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

    public List<RailGroup> groupsAt(BlockPos node) {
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
        this.connectionLifecycle.validate(level, group, gameTime);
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
        return this.connectionLifecycle.findHoldingGroup(level, connection);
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

    public void unindexConnection(RailConnection connection) {
        UUID cargoId = connection.cargo.getUniqueId();
        this.connectionIndex.remove(connection.interfacePos, connection.pathId, cargoId, connection);
    }

    public void reindexConnectionPath(RailConnection connection, UUID previousPath) {
        this.connectionIndex.movePath(connection.interfacePos, previousPath,
            connection.pathId, connection);
    }

    void expediteRestore(BlockPos interfacePos) {
        this.attachmentRestorer.expedite(interfacePos);
    }

    void expediteAllRestores() {
        this.attachmentRestorer.expediteAll();
    }

    public boolean isGroupPowered(RailGroup group) {
        return this.groupController.isPowered(group);
    }

    void releaseByInterface(ServerLevel level, BlockPos interfacePos, long gameTime,
                            boolean removePersistent) {
        this.connectionLifecycle.releaseByInterface(level, interfacePos, gameTime, removePersistent);
    }

    void persistBeforeInterfaceUnload(ServerLevel level, BlockPos interfacePos) {
        this.connectionLifecycle.persistBeforeUnload(level, interfacePos);
    }

    public void release(ServerLevel level, BlockPos interfacePos, long gameTime, RailGroupId groupId,
                        boolean removePersistent) {
        this.connectionLifecycle.release(level, interfacePos, gameTime, groupId, removePersistent);
    }

    public void persist(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT) {
        this.connectionLifecycle.persist(level, group, connection, projectionT);
    }

    public void persistConnection(ServerLevel level, RailGroup group, RailConnection connection,
                                  Double projectionT) {
        this.connectionLifecycle.persist(level, group, connection, projectionT);
    }

    public void restoreRailCenterOfMass(RailConnection connection) {
        this.motionController.restoreRailCenterOfMass(connection);
    }

    public void removeRestore(BlockPos interfacePos) {
        this.attachmentRestorer.remove(interfacePos);
    }

    public void enqueueRestore(BlockPos interfacePos,
                               CargoRailAttachmentSavedData.Attachment attachment, long tick) {
        this.attachmentRestorer.enqueue(interfacePos, attachment, tick);
    }

    public void addCaptureCooldown(BlockPos interfacePos, RailGroupId groupId, long gameTime) {
        this.captureService.addCooldown(interfacePos, groupId, gameTime);
    }

    void applySlidingDamping(ServerLevel level) {
        this.motionController.applySlidingDamping(level);
    }
}
