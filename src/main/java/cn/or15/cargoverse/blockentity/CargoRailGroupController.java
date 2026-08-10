package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.mixin.sable.MassTrackerAccessor;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static cn.or15.cargoverse.blockentity.CargoRailManager.*;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

import static cn.or15.cargoverse.blockentity.CargoRailManager.*;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

/** Owns rail-group topology materialization, power state, and affected connection reconciliation. */
final class CargoRailGroupController {
    private final CargoRailLevelRuntime runtime;

    CargoRailGroupController(CargoRailLevelRuntime runtime) {
        this.runtime = runtime;
    }

    void ensureGroups(ServerLevel level) {
        CargoRailTopologyRuntime.Update update = this.runtime.topologyRuntime.poll(
            () -> CargoRailPathSavedData.get(level).all());
        if (update == null) return;
        if (!update.full()) {
            rebuildAffectedComponents(level, update);
            return;
        }
        this.runtime.groupByRail.clear();
        this.runtime.groupsAtNode.clear();
        this.runtime.groupsByPath.clear();
        this.runtime.groups.clear();
        this.runtime.captureEndpoints.clear();
        this.runtime.lastGroupTick.clear();
        this.runtime.rails.entrySet().removeIf(entry -> !isRail(entry.getValue()));

        addGroups(update.allPaths());
        Set<UUID> livePaths = this.runtime.groupsByPath.keySet();
        this.runtime.poweredByPath.keySet().retainAll(livePaths);
        addCaptureEndpoints(this.runtime.groups);
        this.reconcileConnections(level, null);
    }

    private void rebuildAffectedComponents(ServerLevel level, CargoRailTopologyRuntime.Update update) {
        Set<BlockPos> seeds = update.seeds();
        CargoRailTopologyIndex.Component current = update.component();
        Set<UUID> oldPathIds = oldComponentPathIds(seeds);
        Set<UUID> replacedPathIds = new HashSet<>(oldPathIds);
        replacedPathIds.addAll(current.pathIds());

        removeGroups(replacedPathIds);
        addGroups(current.paths());
        this.runtime.captureEndpoints.removeIf(endpoint -> replacedPathIds.contains(endpoint.group().pathId));
        List<RailGroup> rebuilt = current.pathIds().stream()
            .map(this.runtime.groupsByPath::get).filter(java.util.Objects::nonNull).toList();
        addCaptureEndpoints(rebuilt);
        this.runtime.poweredByPath.keySet().removeIf(id -> oldPathIds.contains(id) && !current.pathIds().contains(id));
        this.runtime.lastGroupTick.keySet().removeIf(replacedPathIds::contains);
        this.reconcileConnections(level, replacedPathIds);
    }

    private Set<UUID> oldComponentPathIds(Set<BlockPos> seeds) {
        Set<UUID> pathIds = new HashSet<>();
        Set<BlockPos> visited = new HashSet<>(seeds);
        List<BlockPos> pending = new ArrayList<>(seeds);
        for (int index = 0; index < pending.size(); index++) {
            for (RailGroup group : this.runtime.groupsAtNode.getOrDefault(pending.get(index), List.of())) {
                if (!pathIds.add(group.pathId)) continue;
                for (BlockPos member : group.members) {
                    if (visited.add(member)) pending.add(member);
                }
            }
        }
        return pathIds;
    }

    private void removeGroups(Set<UUID> pathIds) {
        if (pathIds.isEmpty()) return;
        List<RailGroup> removed = this.runtime.groups.stream()
            .filter(group -> pathIds.contains(group.pathId)).toList();
        this.runtime.groups.removeAll(removed);
        for (RailGroup group : removed) {
            this.runtime.groupsByPath.remove(group.pathId, group);
            for (BlockPos node : group.members) {
                List<RailGroup> incident = this.runtime.groupsAtNode.get(node);
                if (incident != null) {
                    incident.remove(group);
                    if (incident.isEmpty()) this.runtime.groupsAtNode.remove(node);
                }
                if (this.runtime.groupByRail.get(node) == group) {
                    List<RailGroup> remaining = this.runtime.groupsAtNode.getOrDefault(node, List.of());
                    if (remaining.isEmpty()) this.runtime.groupByRail.remove(node);
                    else this.runtime.groupByRail.put(node, remaining.getFirst());
                }
            }
        }
    }

    private void addGroups(Iterable<CargoRailPathSavedData.Path> paths) {
        for (CargoRailPathSavedData.Path path : paths) {
            List<BlockPos> nodes = path.nodes();
            if (nodes.stream().anyMatch(pos -> !this.runtime.rails.containsKey(pos))) continue;
            CargoRailBlockEntity firstEntity = this.runtime.rails.get(path.startNode());
            SubLevel owner = subLevel(firstEntity);
            if (owner != null && !(owner instanceof ServerSubLevel)) continue;
            if (!sameSubLevel(subLevel(this.runtime.rails.get(path.endNode())), owner)) continue;
            ServerSubLevel main = owner instanceof ServerSubLevel serverSubLevel ? serverSubLevel : null;
            if (main != null && main.getUniqueId() == null) continue;
            RailGroup group = RailGroup.createPath(main, path, nodes);
            this.runtime.groups.add(group);
            this.runtime.groupsByPath.put(group.pathId, group);
            for (BlockPos node : nodes) {
                this.runtime.groupsAtNode.computeIfAbsent(node, ignored -> new ArrayList<>()).add(group);
                this.runtime.groupByRail.putIfAbsent(node, group);
            }
        }
    }

    private void addCaptureEndpoints(Iterable<RailGroup> candidates) {
        for (RailGroup group : candidates) {
            BlockPos start = group.members.getFirst();
            BlockPos end = group.members.getLast();
            if (this.runtime.groupsAtNode.getOrDefault(start, List.of()).size() == 1)
                this.runtime.captureEndpoints.add(new RailEndpoint(group, start, group.minT));
            if (!end.equals(start) && this.runtime.groupsAtNode.getOrDefault(end, List.of()).size() == 1)
                this.runtime.captureEndpoints.add(new RailEndpoint(group, end, group.maxT));
        }
    }

    void synchronizeGroupPower(ServerLevel level, RailGroup group) {
        // POWERED is a property of an individual node. A path becomes
        // movable only when both of its endpoints are powered.
        for (BlockPos member : group.members) {
            CargoRailBlockEntity rail = this.runtime.rails.get(member);
            if (!isRail(rail)) continue;
            BlockState state = rail.getBlockState();
            boolean powered = level.hasNeighborSignal(member);
            if (state.getValue(CargoRailBlock.POWERED) != powered) {
                level.setBlock(member, state.setValue(CargoRailBlock.POWERED, powered), Block.UPDATE_CLIENTS);
            }
        }
        boolean powered = group.members.size() == 2 && group.members.stream().allMatch(member -> {
            CargoRailBlockEntity rail = this.runtime.rails.get(member);
            return isRail(rail) && rail.getBlockState().getValue(CargoRailBlock.POWERED);
        });
        this.runtime.poweredByPath.put(group.pathId, powered);
    }

    void reconcileConnections(ServerLevel level, Set<UUID> affectedPathIds) {
        long gameTime = level.getGameTime();
        List<BlockPos> release = new ArrayList<>();
        Map<BlockPos, RailConnection> candidates = new LinkedHashMap<>();
        if (affectedPathIds == null) {
            candidates.putAll(this.runtime.connections);
        } else {
            for (UUID pathId : affectedPathIds) {
                candidates.putAll(this.runtime.connectionIndex.forPath(pathId));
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
}

