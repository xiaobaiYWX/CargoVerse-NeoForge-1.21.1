package cn.or15.cargoverse.navigation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

/** Position-only source topology; never retains block entities, levels or its owning network. */
public final class NavigationKineticSourceIndex {
    private static final int MAX_CACHED_ROOTS = 32;
    private final Map<BlockPos, Node> nodes = new HashMap<>();
    private final Map<BlockPos, List<BlockPos>> children = new HashMap<>();
    private final Map<BlockPos, List<BlockPos>> descendants = new LinkedHashMap<>(16, 0.75F, true);
    private long generation;
    private int observed;
    private boolean changed;

    public void beginUpdate() {
        generation++;
        observed = 0;
        changed = false;
    }

    public void observe(BlockPos position, BlockPos source) {
        observed++;
        Node node = nodes.get(position);
        if (node == null) {
            nodes.put(position.immutable(), new Node(source.immutable(), generation));
            changed = true;
        } else {
            if (!node.source.equals(source)) {
                node.source = source.immutable();
                changed = true;
            }
            node.generation = generation;
        }
    }

    public void finishUpdate() {
        if (nodes.size() != observed) {
            nodes.values().removeIf(node -> node.generation != generation);
            changed = true;
        }
        if (!changed) return;
        children.clear();
        descendants.clear();
        nodes.forEach((position, node) -> children.computeIfAbsent(node.source,
            ignored -> new ArrayList<>()).add(position));
    }

    public List<BlockPos> descendantsOf(BlockPos root) {
        var cached = descendants.get(root);
        if (cached != null) return cached;
        // Nested guides may share most descendants. Bound retained lists instead of growing G×N forever.
        if (descendants.size() >= MAX_CACHED_ROOTS) descendants.remove(descendants.keySet().iterator().next());
        var result = collectDescendants(root);
        descendants.put(root.immutable(), result);
        return result;
    }

    private List<BlockPos> collectDescendants(BlockPos root) {
        var result = new ArrayList<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        queue.add(root);
        visited.add(root);
        while (!queue.isEmpty()) {
            for (BlockPos child : children.getOrDefault(queue.removeFirst(), List.of())) {
                if (!visited.add(child)) continue;
                result.add(child);
                queue.addLast(child);
            }
        }
        return List.copyOf(result);
    }

    private static final class Node {
        private BlockPos source;
        private long generation;
        private Node(BlockPos source, long generation) {
            this.source = source;
            this.generation = generation;
        }
    }
}
