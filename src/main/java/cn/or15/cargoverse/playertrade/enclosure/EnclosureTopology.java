package cn.or15.cargoverse.playertrade.enclosure;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Planar half-edge walks, not an exponential search through every possible cycle. */
public final class EnclosureTopology {
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    public static List<BlockPos> outerBoundary(Map<BlockPos,Set<BlockPos>> graph,BlockPos core) {
        var visited = new HashSet<Edge>();
        List<BlockPos> selected = List.of();
        long selectedArea = 0;
        for (var start : graph.keySet()) for (int direction = 0; direction < 4; direction++) {
            var first = new Edge(start, start.relative(DIRECTIONS[direction]));
            if (!graph.get(start).contains(first.to) || visited.contains(first)) continue;
            var walk = new ArrayList<BlockPos>();
            var edge = first;
            do {
                visited.add(edge);
                walk.add(edge.from);
                int back = direction(edge.to, edge.from);
                for (int turn = 1; turn <= 4; turn++) {
                    var next = edge.to.relative(DIRECTIONS[(back + turn) % 4]);
                    if (graph.get(edge.to).contains(next)) { edge = new Edge(edge.to, next); break; }
                }
            } while (!edge.equals(first));

            // Bridges are traversed twice by an outer face; articulation points can join
            // several rings. Split the walk into simple cycles so neither merges pens.
            var path = new ArrayList<BlockPos>();
            var indices = new HashMap<BlockPos, Integer>();
            walk.add(start);
            for (var pos : walk) {
                Integer previous = indices.get(pos);
                if (previous == null) { indices.put(pos, path.size()); path.add(pos); continue; }
                var cycle = path.subList(previous, path.size());
                long area = signedArea(cycle);
                if (area > 0 && cycle.contains(core) && (cycle.size() > selected.size()
                    || cycle.size() == selected.size() && area >= selectedArea)) {
                    var candidate = canonical(cycle);
                    if (cycle.size() > selected.size() || area > selectedArea || precedes(candidate, selected)) {
                        selected = candidate;
                        selectedArea = area;
                    }
                }
                for (int index = path.size() - 1; index > previous; index--) indices.remove(path.remove(index));
            }
        }
        return selected;
    }

    private static boolean precedes(List<BlockPos> candidate, List<BlockPos> selected) {
        for (int index = 0; index < candidate.size(); index++) {
            int order = candidate.get(index).compareTo(selected.get(index));
            if (order != 0) return order < 0;
        }
        return false;
    }

    private static int direction(BlockPos from, BlockPos to) {
        for (int index = 0; index < 4; index++) if (from.relative(DIRECTIONS[index]).equals(to)) return index;
        throw new IllegalArgumentException("Enclosure edges must join horizontal neighbours");
    }

    private static long signedArea(List<BlockPos> cycle) {
        long area = 0;
        for (int index = 0; index < cycle.size(); index++) {
            var a = cycle.get(index); var b = cycle.get((index + 1) % cycle.size());
            area += (long)a.getX() * b.getZ() - (long)b.getX() * a.getZ();
        }
        return area;
    }

    private static List<BlockPos> canonical(List<BlockPos> cycle) {
        int first = 0;
        for (int index = 1; index < cycle.size(); index++)
            if (cycle.get(index).compareTo(cycle.get(first)) < 0) first = index;
        var result = new ArrayList<BlockPos>(cycle.size());
        for (int index = 0; index < cycle.size(); index++) result.add(cycle.get((first + index) % cycle.size()));
        return List.copyOf(result);
    }

    private record Edge(BlockPos from, BlockPos to) {}
    private EnclosureTopology() {}
}
