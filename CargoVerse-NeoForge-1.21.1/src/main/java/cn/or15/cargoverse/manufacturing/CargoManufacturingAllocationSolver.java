package cn.or15.cargoverse.manufacturing;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Finds a complete allocation when exact items and overlapping tags compete. */
final class CargoManufacturingAllocationSolver {
    private CargoManufacturingAllocationSolver() {
    }

    static Solution solve(
        List<CargoManufacturingItemMatcher.SlotStack> slots,
        List<CargoManufacturingPlatformDefinition.ItemCost> costs
    ) {
        int source = 0;
        int firstSlot = 1;
        int firstCost = firstSlot + slots.size();
        int sink = firstCost + costs.size();
        Flow flow = new Flow(sink + 1);
        Edge[][] assignments = new Edge[slots.size()][costs.size()];

        for (int slotIndex = 0; slotIndex < slots.size(); slotIndex++) {
            var slot = slots.get(slotIndex);
            flow.add(source, firstSlot + slotIndex, slot.stack().getCount());
            for (int costIndex = 0; costIndex < costs.size(); costIndex++) {
                if (costs.get(costIndex).ingredient().matches(slot.stack())) {
                    assignments[slotIndex][costIndex] = flow.add(
                        firstSlot + slotIndex, firstCost + costIndex,
                        slot.stack().getCount());
                }
            }
        }

        int requiredTotal = 0;
        for (int costIndex = 0; costIndex < costs.size(); costIndex++) {
            int count = costs.get(costIndex).count();
            requiredTotal += count;
            flow.add(firstCost + costIndex, sink, count);
        }
        int allocatedTotal = flow.max(source, sink);

        List<CargoManufacturingItemMatcher.Debit> debits = new ArrayList<>();
        List<CargoManufacturingItemMatcher.Requirement> requirements =
            new ArrayList<>();
        for (int costIndex = 0; costIndex < costs.size(); costIndex++) {
            var cost = costs.get(costIndex);
            int available = 0;
            int allocated = 0;
            for (int slotIndex = 0; slotIndex < slots.size(); slotIndex++) {
                Edge edge = assignments[slotIndex][costIndex];
                if (edge == null) continue;
                var slot = slots.get(slotIndex);
                available += slot.stack().getCount();
                int used = edge.flow();
                if (used <= 0) continue;
                allocated += used;
                debits.add(new CargoManufacturingItemMatcher.Debit(slot.slot(),
                    costIndex, slot.stack().copyWithCount(used)));
            }
            requirements.add(new CargoManufacturingItemMatcher.Requirement(
                costIndex, cost.ingredient(), cost.count(), available,
                allocated));
        }
        return new Solution(allocatedTotal == requiredTotal, requirements,
            debits);
    }

    record Solution(boolean sufficient,
                    List<CargoManufacturingItemMatcher.Requirement> requirements,
                    List<CargoManufacturingItemMatcher.Debit> debits) {
        Solution {
            requirements = List.copyOf(requirements);
            debits = List.copyOf(debits);
        }
    }

    private static final class Flow {
        private final List<Edge>[] graph;
        private int[] level;
        private int[] next;

        @SuppressWarnings("unchecked")
        private Flow(int nodes) {
            graph = new List[nodes];
            for (int index = 0; index < nodes; index++) {
                graph[index] = new ArrayList<>();
            }
        }

        private Edge add(int from, int to, int capacity) {
            Edge forward = new Edge(to, graph[to].size(), capacity);
            Edge reverse = new Edge(from, graph[from].size(), 0);
            graph[from].add(forward);
            graph[to].add(reverse);
            return forward;
        }

        private int max(int source, int sink) {
            int total = 0;
            while (buildLevels(source, sink)) {
                next = new int[graph.length];
                int sent;
                while ((sent = send(source, sink, Integer.MAX_VALUE)) > 0) {
                    total += sent;
                }
            }
            return total;
        }

        private boolean buildLevels(int source, int sink) {
            level = new int[graph.length];
            Arrays.fill(level, -1);
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            level[source] = 0;
            queue.add(source);
            while (!queue.isEmpty()) {
                int node = queue.removeFirst();
                for (Edge edge : graph[node]) {
                    if (edge.capacity > 0 && level[edge.to] < 0) {
                        level[edge.to] = level[node] + 1;
                        queue.addLast(edge.to);
                    }
                }
            }
            return level[sink] >= 0;
        }

        private int send(int node, int sink, int amount) {
            if (node == sink) return amount;
            for (; next[node] < graph[node].size(); next[node]++) {
                Edge edge = graph[node].get(next[node]);
                if (edge.capacity <= 0
                    || level[edge.to] != level[node] + 1) continue;
                int sent = send(edge.to, sink,
                    Math.min(amount, edge.capacity));
                if (sent <= 0) continue;
                edge.capacity -= sent;
                graph[edge.to].get(edge.reverse).capacity += sent;
                return sent;
            }
            return 0;
        }
    }

    private static final class Edge {
        private final int to;
        private final int reverse;
        private final int originalCapacity;
        private int capacity;

        private Edge(int to, int reverse, int capacity) {
            this.to = to;
            this.reverse = reverse;
            this.capacity = capacity;
            this.originalCapacity = capacity;
        }

        private int flow() {
            return originalCapacity - capacity;
        }
    }
}
