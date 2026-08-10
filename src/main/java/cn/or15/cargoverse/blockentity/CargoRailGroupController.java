package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoRailBlock;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isRail;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.nearestMember;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.sameSubLevel;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;


/** Owns rail-group topology materialization, power state, and affected connection reconciliation. */
final class CargoRailGroupController {
    private final CargoRailGroupContext runtime;
    private final CargoRailGroupState state = new CargoRailGroupState();

    CargoRailGroupController(CargoRailGroupContext runtime) {
        this.runtime = runtime;
    }

    void ensureGroups(ServerLevel level) {
        CargoRailTopologyRuntime.Update update = this.runtime.pollTopology(level);
        if (update == null) return;
        if (!update.full()) {
            rebuildAffectedComponents(level, update);
            return;
        }
        this.state.clearTopology();
        this.runtime.pruneInvalidRails();

        addGroups(update.allPaths());
        this.state.retainPowerForLivePaths();
        this.state.rebuildCaptureEndpoints(this.state.groups());
        this.reconcileConnections(level, null);
    }

    private void rebuildAffectedComponents(ServerLevel level, CargoRailTopologyRuntime.Update update) {
        Set<BlockPos> seeds = update.seeds();
        CargoRailTopologyIndex.Component current = update.component();
        Set<UUID> oldPathIds = this.state.pathIdsConnectedTo(seeds);
        Set<UUID> replacedPathIds = new HashSet<>(oldPathIds);
        replacedPathIds.addAll(current.pathIds());

        this.state.remove(replacedPathIds);
        addGroups(current.paths());
        this.state.removeCaptureEndpoints(replacedPathIds);
        List<RailGroup> rebuilt = current.pathIds().stream()
            .map(this.state::groupForPath).filter(java.util.Objects::nonNull).toList();
        this.state.rebuildCaptureEndpoints(rebuilt);
        this.state.removeObsoletePower(oldPathIds, current.pathIds());
        this.state.forgetTicks(replacedPathIds);
        this.reconcileConnections(level, replacedPathIds);
    }

    private void addGroups(Iterable<CargoRailPathSavedData.Path> paths) {
        for (CargoRailPathSavedData.Path path : paths) {
            List<BlockPos> nodes = path.nodes();
            if (nodes.stream().anyMatch(pos -> !this.runtime.hasRail(pos))) continue;
            CargoRailBlockEntity firstEntity = this.runtime.railAt(path.startNode());
            SubLevel owner = subLevel(firstEntity);
            if (owner != null && !(owner instanceof ServerSubLevel)) continue;
            if (!sameSubLevel(subLevel(this.runtime.railAt(path.endNode())), owner)) continue;
            ServerSubLevel main = owner instanceof ServerSubLevel serverSubLevel ? serverSubLevel : null;
            if (main != null && main.getUniqueId() == null) continue;
            RailGroup group = CargoRailGroupFactory.createPath(main, path, nodes);
            this.state.add(group);
        }
    }

    void synchronizeGroupPower(ServerLevel level, RailGroup group) {
        // POWERED is a property of an individual node. A path becomes
        // movable only when both of its endpoints are powered.
        for (BlockPos member : group.members) {
            CargoRailBlockEntity rail = this.runtime.railAt(member);
            if (!isRail(rail)) continue;
            BlockState state = rail.getBlockState();
            boolean powered = level.hasNeighborSignal(member);
            if (state.getValue(CargoRailBlock.POWERED) != powered) {
                level.setBlock(member, state.setValue(CargoRailBlock.POWERED, powered), Block.UPDATE_CLIENTS);
            }
        }
        boolean powered = group.members.size() == 2 && group.members.stream().allMatch(member -> {
            CargoRailBlockEntity rail = this.runtime.railAt(member);
            return isRail(rail) && rail.getBlockState().getValue(CargoRailBlock.POWERED);
        });
        this.state.setPowered(group, powered);
    }

    void reconcileConnections(ServerLevel level, Set<UUID> affectedPathIds) {
        long gameTime = level.getGameTime();
        List<BlockPos> release = new ArrayList<>();
        Map<BlockPos, RailConnection> candidates = new LinkedHashMap<>();
        if (affectedPathIds == null) {
            candidates.putAll(this.runtime.connectionMapSnapshot());
        } else {
            for (UUID pathId : affectedPathIds) {
                candidates.putAll(this.runtime.connectionsForPath(pathId));
            }
        }
        for (Map.Entry<BlockPos, RailConnection> entry : candidates.entrySet()) {
            RailConnection connection = entry.getValue();
            RailGroup group = this.runtime.findHoldingGroup(level, connection);
            if (group == null) {
                release.add(entry.getKey());
            } else {
                connection.groupController = group.controller;
                connection.railMemberPos = nearestMember(level, group, connection.interfacePos);
            }
        }
        for (BlockPos interfacePos : release) this.runtime.release(level, interfacePos, gameTime, null, false);
    }

    List<RailGroup> groupsAt(BlockPos node) {
        return this.state.groupsAt(node);
    }

    RailGroup groupForPath(UUID pathId) {
        return this.state.groupForPath(pathId);
    }

    int groupCount() {
        return this.state.groupCount();
    }

    int captureEndpointCount() {
        return this.state.captureEndpoints().size();
    }

    List<RailEndpoint> captureEndpoints() {
        return this.state.captureEndpoints();
    }

    boolean isPowered(RailGroup group) {
        return this.state.isPowered(group);
    }

    boolean beginGroupTick(RailGroup group, long gameTime) {
        return this.state.beginTick(group, gameTime);
    }
}
