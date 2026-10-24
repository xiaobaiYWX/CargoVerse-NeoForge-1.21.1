package cn.or15.cargoverse.playertrade;

import java.util.*;
import net.minecraft.core.BlockPos;

/** Published, world-independent graph proof. A BFS parent alone is never a cut certificate. */
final class PlayerTradeLogisticsTopology {
    final Map<BlockPos, Set<BlockPos>> edges = new HashMap<>();
    final Map<BlockPos, BlockPos> parents = new HashMap<>();
    final Map<BlockPos, Set<BlockPos>> children = new HashMap<>();
    final Map<BlockPos, Set<BlockPos>> endpointMembers;
    final Map<BlockPos, Set<BlockPos>> attachments;
    private final Map<BlockPos, Set<BlockPos>> routeNodes = new HashMap<>();
    private final Set<BlockPos> coreMembers;
    final boolean tree;

    PlayerTradeLogisticsTopology(Map<BlockPos, Integer> distances, Map<BlockPos, PlayerTradeTunnelShape> layouts,
        Set<BlockPos> liveNodes, Map<BlockPos, Set<BlockPos>> endpointAttachments,
        Map<BlockPos, Set<BlockPos>> endpointMembers, Collection<BlockPos> coreMembers) {
        this.endpointMembers = Map.copyOf(endpointMembers);
        this.attachments = Map.copyOf(endpointAttachments);
        this.coreMembers = Set.copyOf(coreMembers);
        int roots = 0, links = 0;
        for (var pos : distances.keySet()) {
            var adjacent = new HashSet<BlockPos>();
            var shape = layouts.get(pos);
            if (shape != null) for (var next : PlayerTradeTunnelConnections.candidates(pos, shape))
                if (distances.containsKey(next) && PlayerTradeTunnelConnections.linked(pos, shape, next, layouts.get(next))) adjacent.add(next);
            edges.put(pos, Set.copyOf(adjacent)); links += adjacent.size();
            if (distances.get(pos) == 1) roots++;
            else for (var next : adjacent) if (distances.get(next) == distances.get(pos) - 1) {
                parents.put(pos, next); children.computeIfAbsent(next, ignored -> new HashSet<>()).add(pos); break;
            }
        }
        tree = !distances.isEmpty() && liveNodes.containsAll(distances.keySet()) && roots == 1
            && parents.size() == distances.size() - 1 && links == 2 * (distances.size() - 1);
        if (!liveNodes.containsAll(distances.keySet())) return;
        for (var endpoint : endpointAttachments.entrySet()) {
            BlockPos attachment = null;
            for (var node : endpoint.getValue()) if (liveNodes.contains(node)
                && (attachment == null || distances.get(node) < distances.get(attachment))) attachment = node;
            if (attachment == null) continue;
            var path = new HashSet<BlockPos>();
            BlockPos cursor = attachment;
            while (cursor != null && liveNodes.contains(cursor)) {
                path.add(cursor);
                if (distances.get(cursor) == 1) break;
                cursor = parents.get(cursor);
            }
            if (cursor != null && distances.get(cursor) == 1) routeNodes.put(endpoint.getKey(), Set.copyOf(path));
        }
    }

    /** An untouched concrete witness stays valid even if some other branch contains a loop. */
    boolean routeAffected(BlockPos endpoint, BlockPos change) {
        return routeAffected(endpoint, change, dependencyNodes(change));
    }
    void preserveUntouched(Set<BlockPos> endpoints, BlockPos change) {
        var nearby = dependencyNodes(change);
        endpoints.removeIf(endpoint -> routeAffected(endpoint, change, nearby));
    }
    private boolean routeAffected(BlockPos endpoint, BlockPos change, Set<BlockPos> nearby) {
        var path = routeNodes.get(endpoint);
        return path == null || coreMembers.contains(change)
            || endpointMembers.getOrDefault(endpoint, Set.of(endpoint)).contains(change)
            || nearby.stream().anyMatch(path::contains);
    }
    private static Set<BlockPos> dependencyNodes(BlockPos change) {
        var nodes = new HashSet<>(PlayerTradeTunnelConnections.affected(change));
        nodes.add(change.below());
        return nodes;
    }
}
