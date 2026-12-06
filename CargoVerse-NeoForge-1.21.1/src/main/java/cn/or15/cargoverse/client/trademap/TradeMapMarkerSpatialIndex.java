package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Small client-side spatial index shared by the three persistent marker stores.
 * Cells match semantic map tiles so both the screen and block renderer can query
 * only markers that may be visible in their current world-space rectangle.
 */
final class TradeMapMarkerSpatialIndex {
    private static final int CELL_BLOCKS = TradeMapTile.WORLD_BLOCKS;
    private static final int MAX_CELLS_PER_ENTRY = 1_024;

    private final Map<Long, LinkedHashSet<String>> markerIdsByCell = new HashMap<>();
    private final LinkedHashSet<String> oversizedMarkerIds = new LinkedHashSet<>();
    private final Map<String, Entry> entriesById = new HashMap<>();
    private long nextOrder;

    void upsert(String markerId, BlockPos position) {
        if (markerId == null || markerId.isBlank() || position == null) return;
        upsert(markerId, position.getX(), position.getZ(),
            position.getX(), position.getZ());
    }

    void upsert(String markerId, int minX, int minZ, int maxX, int maxZ) {
        if (markerId == null || markerId.isBlank()) return;
        int safeMinX = Math.min(minX, maxX);
        int safeMinZ = Math.min(minZ, maxZ);
        int safeMaxX = Math.max(minX, maxX);
        int safeMaxZ = Math.max(minZ, maxZ);
        Entry previous = this.entriesById.get(markerId);
        if (previous != null && previous.minX == safeMinX
            && previous.minZ == safeMinZ && previous.maxX == safeMaxX
            && previous.maxZ == safeMaxZ) return;
        long order = previous == null ? this.nextOrder++ : previous.order;
        if (previous != null) removeFromCells(markerId, previous);
        Entry entry = createEntry(safeMinX, safeMinZ, safeMaxX, safeMaxZ, order);
        this.entriesById.put(markerId, entry);
        if (entry.oversized) {
            this.oversizedMarkerIds.add(markerId);
        } else {
            for (long cell : entry.cells) {
                this.markerIdsByCell.computeIfAbsent(cell,
                    ignored -> new LinkedHashSet<>()).add(markerId);
            }
        }
    }

    void remove(String markerId) {
        if (markerId == null) return;
        Entry removed = this.entriesById.remove(markerId);
        if (removed != null) removeFromCells(markerId, removed);
    }

    void clear() {
        this.markerIdsByCell.clear();
        this.oversizedMarkerIds.clear();
        this.entriesById.clear();
        this.nextOrder = 0L;
    }

    List<String> idsInside(double minX, double minZ, double maxX, double maxZ) {
        if (!Double.isFinite(minX) || !Double.isFinite(minZ)
            || !Double.isFinite(maxX) || !Double.isFinite(maxZ)
            || maxX < minX || maxZ < minZ) return List.of();
        int minCellX = cellCoordinate(minX);
        int minCellZ = cellCoordinate(minZ);
        int maxCellX = cellCoordinate(maxX);
        int maxCellZ = cellCoordinate(maxZ);
        ArrayList<Match> matches = new ArrayList<>();
        HashSet<String> matchedIds = new HashSet<>();
        collectMatches(this.oversizedMarkerIds, matchedIds, matches,
            minX, minZ, maxX, maxZ);
        for (int cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
            for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
                LinkedHashSet<String> markerIds = this.markerIdsByCell.get(
                    cellKey(cellX, cellZ));
                if (markerIds == null) continue;
                collectMatches(markerIds, matchedIds, matches,
                    minX, minZ, maxX, maxZ);
            }
        }
        matches.sort(Comparator.comparingLong(Match::order));
        return matches.stream().map(Match::markerId).toList();
    }

    private void collectMatches(Iterable<String> markerIds,
                                HashSet<String> matchedIds,
                                ArrayList<Match> matches,
                                double minX, double minZ,
                                double maxX, double maxZ) {
        for (String markerId : markerIds) {
            if (!matchedIds.add(markerId)) continue;
            Entry entry = this.entriesById.get(markerId);
            if (entry != null && entry.maxX >= minX && entry.minX <= maxX
                && entry.maxZ >= minZ && entry.minZ <= maxZ) {
                matches.add(new Match(markerId, entry.order));
            }
        }
    }

    private void removeFromCells(String markerId, Entry entry) {
        if (entry.oversized) {
            this.oversizedMarkerIds.remove(markerId);
            return;
        }
        for (long cell : entry.cells) {
            LinkedHashSet<String> markerIds = this.markerIdsByCell.get(cell);
            if (markerIds == null) continue;
            markerIds.remove(markerId);
            if (markerIds.isEmpty()) this.markerIdsByCell.remove(cell);
        }
    }

    private static Entry createEntry(int minX, int minZ, int maxX, int maxZ,
                                     long order) {
        int minCellX = Math.floorDiv(minX, CELL_BLOCKS);
        int minCellZ = Math.floorDiv(minZ, CELL_BLOCKS);
        int maxCellX = Math.floorDiv(maxX, CELL_BLOCKS);
        int maxCellZ = Math.floorDiv(maxZ, CELL_BLOCKS);
        long width = (long) maxCellX - minCellX + 1L;
        long height = (long) maxCellZ - minCellZ + 1L;
        if (width * height > MAX_CELLS_PER_ENTRY) {
            return new Entry(minX, minZ, maxX, maxZ, order, true, List.of());
        }
        ArrayList<Long> cells = new ArrayList<>((int) (width * height));
        for (int cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
            for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
                cells.add(cellKey(cellX, cellZ));
            }
        }
        return new Entry(minX, minZ, maxX, maxZ, order, false,
            List.copyOf(cells));
    }

    private static int cellCoordinate(double coordinate) {
        return (int) Math.floor(coordinate / CELL_BLOCKS);
    }

    private static long cellKey(int cellX, int cellZ) {
        return ((long) cellX << 32) ^ (cellZ & 0xffffffffL);
    }

    private record Entry(int minX, int minZ, int maxX, int maxZ,
                         long order, boolean oversized, List<Long> cells) {
    }

    private record Match(String markerId, long order) {
    }
}
