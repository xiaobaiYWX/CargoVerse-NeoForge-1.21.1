package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

/** Removes isolated visual land specks without changing the persistent semantic map. */
final class TradeMapSmallLandFilter {
    static final int MIN_VISIBLE_LAND_CELLS = 4;
    private static final int[] NEIGHBOR_X = {-1, 1, 0, 0};
    private static final int[] NEIGHBOR_Z = {0, 0, -1, 1};
    private static final TradeMapFillRegion[] REPLACEMENT_ORDER = {
        TradeMapFillRegion.WATER,
        TradeMapFillRegion.VOID,
        TradeMapFillRegion.LAVA
    };

    static void apply(TradeMapRenderCell[][] cells) {
        if (cells.length == 0 || cells[0].length == 0) return;
        int height = cells.length;
        int width = cells[0].length;
        boolean[] visited = new boolean[width * height];
        int[] queue = new int[width * height];
        int[] surroundingCounts = new int[TradeMapFillRegion.values().length];

        for (int start = 0; start < visited.length; start++) {
            int startX = start % width;
            int startZ = start / width;
            if (visited[start] || !cells[startZ][startX].isLand()) continue;
            java.util.Arrays.fill(surroundingCounts, 0);
            int read = 0;
            int write = 0;
            boolean touchesSnapshotEdge = false;
            visited[start] = true;
            queue[write++] = start;
            while (read < write) {
                int current = queue[read++];
                int cellX = current % width;
                int cellZ = current / width;
                if (cellX == 0 || cellX == width - 1
                    || cellZ == 0 || cellZ == height - 1) {
                    touchesSnapshotEdge = true;
                }
                for (int direction = 0; direction < NEIGHBOR_X.length; direction++) {
                    int neighborX = cellX + NEIGHBOR_X[direction];
                    int neighborZ = cellZ + NEIGHBOR_Z[direction];
                    if (neighborX < 0 || neighborX >= width
                        || neighborZ < 0 || neighborZ >= height) continue;
                    int neighbor = neighborZ * width + neighborX;
                    TradeMapRenderCell neighborCell = cells[neighborZ][neighborX];
                    if (neighborCell.isLand()) {
                        if (!visited[neighbor]) {
                            visited[neighbor] = true;
                            queue[write++] = neighbor;
                        }
                    } else {
                        surroundingCounts[neighborCell.region().ordinal()]++;
                    }
                }
            }
            if (touchesSnapshotEdge || write >= MIN_VISIBLE_LAND_CELLS) continue;
            TradeMapFillRegion replacement = dominantExploredRegion(surroundingCounts);
            if (replacement == null) continue;
            TradeMapRenderCell replacementCell =
                TradeMapRenderCell.withoutSurface(replacement);
            for (int index = 0; index < write; index++) {
                int cell = queue[index];
                cells[cell / width][cell % width] = replacementCell;
            }
        }
    }

    private static TradeMapFillRegion dominantExploredRegion(int[] counts) {
        TradeMapFillRegion selected = null;
        int selectedCount = 0;
        for (TradeMapFillRegion candidate : REPLACEMENT_ORDER) {
            int count = counts[candidate.ordinal()];
            if (count > selectedCount) {
                selected = candidate;
                selectedCount = count;
            }
        }
        return selected;
    }

    private TradeMapSmallLandFilter() {
    }
}
