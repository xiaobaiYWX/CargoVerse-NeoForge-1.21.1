package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Encapsulates all mutable indexes derived from materialized rail groups. */
final class CargoRailGroupState {
    private final Map<BlockPos, List<RailGroup>> groupsAtNode = new HashMap<>();
    private final Map<UUID, RailGroup> groupsByPath = new HashMap<>();
    private final List<RailGroup> groups = new ArrayList<>();
    private final Map<UUID, Long> lastGroupTick = new HashMap<>();
    private final Map<UUID, Boolean> poweredByPath = new HashMap<>();
    private final List<RailEndpoint> captureEndpoints = new ArrayList<>();

    void clearTopology() {
        this.groupsAtNode.clear();
        this.groupsByPath.clear();
        this.groups.clear();
        this.captureEndpoints.clear();
        this.lastGroupTick.clear();
    }

    void add(RailGroup group) {
        this.groups.add(group);
        this.groupsByPath.put(group.pathId, group);
        for (BlockPos node : group.members) {
            this.groupsAtNode.computeIfAbsent(node, ignored -> new ArrayList<>()).add(group);
        }
    }

    Set<UUID> pathIdsConnectedTo(Set<BlockPos> seeds) {
        Set<UUID> pathIds = new HashSet<>();
        Set<BlockPos> visited = new HashSet<>(seeds);
        List<BlockPos> pending = new ArrayList<>(seeds);
        for (int index = 0; index < pending.size(); index++) {
            for (RailGroup group : groupsAt(pending.get(index))) {
                if (!pathIds.add(group.pathId)) continue;
                for (BlockPos member : group.members) {
                    if (visited.add(member)) pending.add(member);
                }
            }
        }
        return pathIds;
    }

    void remove(Set<UUID> pathIds) {
        if (pathIds.isEmpty()) return;
        List<RailGroup> removed = this.groups.stream()
            .filter(group -> pathIds.contains(group.pathId)).toList();
        this.groups.removeAll(removed);
        for (RailGroup group : removed) {
            this.groupsByPath.remove(group.pathId, group);
            for (BlockPos node : group.members) {
                List<RailGroup> incident = this.groupsAtNode.get(node);
                if (incident != null) {
                    incident.remove(group);
                    if (incident.isEmpty()) this.groupsAtNode.remove(node);
                }
            }
        }
    }

    void rebuildCaptureEndpoints(Iterable<RailGroup> candidates) {
        for (RailGroup group : candidates) {
            BlockPos start = group.members.getFirst();
            BlockPos end = group.members.getLast();
            if (groupsAt(start).size() == 1)
                this.captureEndpoints.add(new RailEndpoint(group, start, group.minT));
            if (!end.equals(start) && groupsAt(end).size() == 1)
                this.captureEndpoints.add(new RailEndpoint(group, end, group.maxT));
        }
    }

    void removeCaptureEndpoints(Set<UUID> pathIds) {
        this.captureEndpoints.removeIf(endpoint -> pathIds.contains(endpoint.group().pathId));
    }

    void retainPowerForLivePaths() {
        this.poweredByPath.keySet().retainAll(this.groupsByPath.keySet());
    }

    void removeObsoletePower(Set<UUID> oldPathIds, Set<UUID> currentPathIds) {
        this.poweredByPath.keySet().removeIf(id -> oldPathIds.contains(id) && !currentPathIds.contains(id));
    }

    void forgetTicks(Set<UUID> pathIds) {
        this.lastGroupTick.keySet().removeIf(pathIds::contains);
    }

    List<RailGroup> groups() { return List.copyOf(this.groups); }
    List<RailGroup> groupsAt(BlockPos node) { return List.copyOf(this.groupsAtNode.getOrDefault(node, List.of())); }
    RailGroup groupForPath(UUID pathId) { return this.groupsByPath.get(pathId); }
    int groupCount() { return this.groupsByPath.size(); }
    List<RailEndpoint> captureEndpoints() { return List.copyOf(this.captureEndpoints); }

    void setPowered(RailGroup group, boolean powered) {
        this.poweredByPath.put(group.pathId, powered);
    }

    boolean isPowered(RailGroup group) {
        return this.poweredByPath.getOrDefault(group.pathId, false);
    }

    boolean beginTick(RailGroup group, long gameTime) {
        Long previous = this.lastGroupTick.put(group.pathId, gameTime);
        return previous == null || previous != gameTime;
    }
}
