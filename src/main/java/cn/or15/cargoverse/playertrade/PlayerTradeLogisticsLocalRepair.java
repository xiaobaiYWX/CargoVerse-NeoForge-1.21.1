package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * Read-only, budget-stepped current-world verification of a bounded tree patch.
 * Never binds endpoints, changes claims, loads chunks or publishes a search draft.
 */
final class PlayerTradeLogisticsLocalRepair {
    static final int MAX_EDITS = 16, MAX_NODES = 64, MAX_PROBES = 256;
    final UUID id;
    final Map<BlockPos, Integer> oldNodes;
    final Map<BlockPos, PlayerTradeTunnelShape> oldLayouts;
    final PlayerTradeLogisticsTopology proof;
    final Set<BlockPos> changes, observed = new HashSet<>(), selected = new HashSet<>(), cut = new HashSet<>();
    final Set<BlockPos> queued = new HashSet<>(), entities = new HashSet<>();
    final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    final Map<BlockPos, PlayerTradeTunnelShape> shapes = new HashMap<>();
    final Map<BlockPos, Set<BlockPos>> links = new HashMap<>();
    boolean failed, critical;

    PlayerTradeLogisticsLocalRepair(UUID id, Map<BlockPos, Integer> nodes,
        Map<BlockPos, PlayerTradeTunnelShape> layouts, Set<BlockPos> changes, PlayerTradeLogisticsTopology proof) {
        this.id = id; oldNodes = nodes; oldLayouts = layouts; this.proof = proof; this.changes = Set.copyOf(changes);
        for (var pos : changes) {
            enqueue(pos);
            for (var near : PlayerTradeTunnelConnections.affected(pos)) if (oldNodes.containsKey(near)) enqueue(near);
            proof.endpointMembers.forEach((root, members) -> { if (members.contains(pos)) members.forEach(this::enqueue); });
        }
    }
    void enqueue(BlockPos pos) {
        if (queued.add(pos.immutable())) {
            if (queued.size() > MAX_PROBES) { failed = true; return; }
            pending.add(pos.immutable());
            observed.addAll(PlayerTradeTunnelConnections.affected(pos)); observed.add(pos.above());
        }
    }
    void markCut(BlockPos child) {
        var descendants = new ArrayDeque<BlockPos>(); descendants.add(child);
        while (!descendants.isEmpty() && !failed) {
            var pos = descendants.removeFirst();
            if (!cut.add(pos)) continue;
            if (cut.size() > MAX_NODES) { failed = true; return; }
            enqueue(pos); descendants.addAll(proof.children.getOrDefault(pos, Set.of()));
        }
    }
    boolean done() { return failed || pending.isEmpty(); }
    void step(ServerLevel level, PlayerTradeLogisticsNetwork network) {
        if (done()) return;
        var pos = pending.removeFirst();
        if (!PlayerTradeLogisticsEndpoints.loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos)
            || network.tunnelPending(pos)) { failed = true; return; }
        var claimed = network.ownerAt(pos);
        if (claimed != null && !claimed.equals(id)) { failed = critical = true; return; }
        var shape = PlayerTradeTunnelConnections.effective(level, pos);
        var previous = oldLayouts.get(pos);
        if (shape != null || previous != null) {
            if (shape != null && !shape.flat() || previous != null && !previous.flat()) { failed = true; return; }
            if (selected.add(pos) && selected.size() > MAX_NODES) { failed = true; return; }
            shapes.put(pos, shape);
            for (var next : proof.edges.getOrDefault(pos, Set.of())) {
                if (!PlayerTradeLogisticsEndpoints.loaded(level, next)) { failed = true; return; }
                if (!PlayerTradeTunnelConnections.linked(pos, shape, next, PlayerTradeTunnelConnections.effective(level, next))) {
                    // This is safe only because proof.tree checked ALL reciprocal graph
                    // edges, and every descendant is then inspected for new escapes below.
                    markCut(Objects.equals(proof.parents.get(pos), next) ? pos : next);
                }
            }
            if (shape != null) for (var next : PlayerTradeTunnelConnections.candidates(pos, shape)) {
                if (!PlayerTradeLogisticsEndpoints.loaded(level, next)) { failed = true; return; }
                var other = PlayerTradeTunnelConnections.effective(level, next);
                if (PlayerTradeTunnelConnections.linked(pos, shape, next, other)) {
                    links.computeIfAbsent(pos, ignored -> new HashSet<>()).add(next);
                    if (oldNodes.containsKey(pos) && oldNodes.containsKey(next)
                        && !proof.edges.getOrDefault(pos, Set.of()).contains(next)) { failed = true; return; }
                    if (!oldNodes.containsKey(next) || !oldNodes.containsKey(pos)) enqueue(next);
                    var owner = network.ownerAt(next);
                    if (owner != null && !owner.equals(id)) { failed = critical = true; return; }
                } else {
                    Direction face = Direction.fromDelta(next.getX() - pos.getX(), next.getY() - pos.getY(), next.getZ() - pos.getZ());
                    if (face == null || !shape.planarPort(face)
                        || !PlayerTradeLogisticsEndpoints.connects(level.getBlockState(next), face.getOpposite())) continue;
                    var entity = PlayerTradeLogisticsEndpoints.resolve(level, next);
                    if (entity instanceof PlayerTradePointBlockEntity otherCore && !id.equals(otherCore.tradePointId())
                        || entity instanceof PlayerTradePointBoundComponent component && network.isActive(component.tradePointId())
                            && !id.equals(component.tradePointId())) { failed = critical = true; return; }
                }
            }
        } else {
            var entity = PlayerTradeLogisticsEndpoints.resolve(level, pos);
            if (entity instanceof PlayerTradePointBlockEntity) {
                if (changes.contains(pos)) { failed = critical = true; return; }
            } else if (entity instanceof PlayerTradePointBoundComponent && entities.add(entity.getBlockPos())) {
                PlayerTradeLogisticsEndpoints.members(entity.getBlockPos(), entity.getBlockState()).forEach(this::enqueue);
            }
            var state = level.getBlockState(pos);
            for (var direction : Direction.Plane.HORIZONTAL) if (PlayerTradeLogisticsEndpoints.connects(state, direction)) enqueue(pos.relative(direction));
        }
        if (pending.isEmpty() && !failed) verifyNewComponents();
    }
    private void verifyNewComponents() {
        var visited = new HashSet<BlockPos>();
        for (var start : selected) if (!oldNodes.containsKey(start) && shapes.get(start) != null && visited.add(start)) {
            var component = new ArrayDeque<BlockPos>(); component.add(start);
            int nodes = 0, edges = 0, anchorEdges = 0;
            while (!component.isEmpty()) {
                var node = component.removeFirst(); nodes++;
                for (var next : links.getOrDefault(node, Set.of())) {
                    if (oldNodes.containsKey(next)) anchorEdges++;
                    else { edges++; if (visited.add(next)) component.add(next); }
                }
            }
            // A new loop or a second old-network attachment could alter shortest
            // paths or restore a cut branch. Never silently prune that situation.
            if (anchorEdges > 1 || edges / 2 >= nodes) { failed = true; return; }
        }
    }
}
