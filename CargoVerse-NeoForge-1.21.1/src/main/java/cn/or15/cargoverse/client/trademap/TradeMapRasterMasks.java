package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import java.util.Arrays;

/** Linear-time raster masks derived once from the low-resolution semantic cell grid. */
final class TradeMapRasterMasks {
    private static final short NO_PROJECTED_SOURCE = -1;
    private static final int[] NEIGHBOR_X = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] NEIGHBOR_Z = {-1, -1, -1, 0, 0, 1, 1, 1};
    private static final int[] CELL_NEIGHBOR_X = {-1, 1, 0, 0};
    private static final int[] CELL_NEIGHBOR_Z = {0, 0, -1, 1};

    private final int cellPixels;
    private final int cellWidth;
    private final int rasterWidth;
    private final int rasterHeight;
    private final TradeMapRenderCell[] cells;
    private final int[] islandIds;
    private final int[] islandHeights;
    private final short[] ownerCells;
    private final boolean[] landPixels;
    private final byte[] boundaryDistances;
    private final byte[] reliefDepths;
    private final short[] reliefSourceCells;
    private final boolean[] reliefOutlines;
    private final short[] heightShadowSourceCells;

    private TradeMapRasterMasks(TradeMapRenderCell[][] sourceCells, int cellPixels,
                                int lodFactor) {
        this.cellPixels = cellPixels;
        this.cellWidth = sourceCells[0].length;
        int cellHeight = sourceCells.length;
        this.rasterWidth = this.cellWidth * cellPixels;
        this.rasterHeight = cellHeight * cellPixels;
        int rasterSize = this.rasterWidth * this.rasterHeight;
        this.cells = new TradeMapRenderCell[this.cellWidth * cellHeight];
        this.islandIds = new int[this.cells.length];
        this.islandHeights = new int[this.cells.length];
        this.ownerCells = new short[rasterSize];
        this.landPixels = new boolean[rasterSize];
        this.boundaryDistances = new byte[rasterSize];
        this.reliefDepths = new byte[rasterSize];
        this.reliefSourceCells = new short[rasterSize];
        this.reliefOutlines = new boolean[rasterSize];
        this.heightShadowSourceCells = new short[rasterSize];
        Arrays.fill(this.reliefSourceCells, NO_PROJECTED_SOURCE);
        Arrays.fill(this.heightShadowSourceCells, NO_PROJECTED_SOURCE);
        flattenCells(sourceCells);
        labelIslandComponents();
        seedLandBoundaries();
        spreadBoundaryDistances();
        buildRelief();
        buildReliefOutlines();
        buildHeightShadows(lodFactor);
    }

    static TradeMapRasterMasks build(TradeMapRenderCell[][] cells, int cellPixels) {
        return build(cells, cellPixels, 1);
    }

    static TradeMapRasterMasks build(TradeMapRenderCell[][] cells, int cellPixels,
                                     int lodFactor) {
        if (cells.length == 0 || cells[0].length == 0 || cellPixels <= 0) {
            throw new IllegalArgumentException("Trade-map raster mask dimensions must be positive");
        }
        return new TradeMapRasterMasks(cells, cellPixels, Math.max(1, lodFactor));
    }

    int rasterIndex(int pixelX, int pixelZ) {
        return pixelZ * this.rasterWidth + pixelX;
    }

    int ownerCell(int rasterIndex) {
        return Short.toUnsignedInt(this.ownerCells[rasterIndex]);
    }

    TradeMapRenderCell cell(int cellIndex) {
        return this.cells[cellIndex];
    }

    int boundaryDistance(int rasterIndex) {
        return Byte.toUnsignedInt(this.boundaryDistances[rasterIndex]);
    }

    int reliefDepth(int rasterIndex) {
        return Byte.toUnsignedInt(this.reliefDepths[rasterIndex]);
    }

    int reliefSourceCell(int rasterIndex) {
        return this.reliefSourceCells[rasterIndex];
    }

    boolean reliefOutline(int rasterIndex) {
        return this.reliefOutlines[rasterIndex];
    }

    int heightShadowSourceCell(int rasterIndex) {
        return this.heightShadowSourceCells[rasterIndex];
    }

    boolean isVisibleLandSample(int sampleX, int sampleZ,
                                int globalBaseSampleX, int globalBaseSampleZ,
                                int lodFactor, int haloCells) {
        int cellX = Math.floorDiv(sampleX - globalBaseSampleX, lodFactor) + haloCells;
        int cellZ = Math.floorDiv(sampleZ - globalBaseSampleZ, lodFactor) + haloCells;
        int cellHeight = this.cells.length / this.cellWidth;
        if (cellX < 0 || cellX >= this.cellWidth
            || cellZ < 0 || cellZ >= cellHeight) return true;
        return this.cells[cellZ * this.cellWidth + cellX].isLand();
    }

    private void flattenCells(TradeMapRenderCell[][] sourceCells) {
        for (int cellZ = 0; cellZ < sourceCells.length; cellZ++) {
            for (int cellX = 0; cellX < this.cellWidth; cellX++) {
                int cellIndex = cellZ * this.cellWidth + cellX;
                TradeMapRenderCell cell = sourceCells[cellZ][cellX];
                this.cells[cellIndex] = cell;
                for (int pixelZ = 0; pixelZ < this.cellPixels; pixelZ++) {
                    int rasterZ = cellZ * this.cellPixels + pixelZ;
                    int row = rasterZ * this.rasterWidth + cellX * this.cellPixels;
                    for (int pixelX = 0; pixelX < this.cellPixels; pixelX++) {
                        int rasterIndex = row + pixelX;
                        this.ownerCells[rasterIndex] = (short) cellIndex;
                        this.landPixels[rasterIndex] = cell.isLand();
                    }
                }
            }
        }
    }

    private void labelIslandComponents() {
        Arrays.fill(this.islandIds, -1);
        Arrays.fill(this.islandHeights, TradeMapSample.NO_SURFACE);
        int[] queue = new int[this.cells.length];
        int[] componentHeights = new int[this.cells.length];
        int componentId = 0;
        for (int start = 0; start < this.cells.length; start++) {
            if (!this.cells[start].isLand() || this.islandIds[start] >= 0) continue;
            int read = 0;
            int write = 0;
            queue[write++] = start;
            this.islandIds[start] = componentId;
            while (read < write) {
                int current = queue[read++];
                componentHeights[read - 1] = this.cells[current].displayHeight();
                int cellX = current % this.cellWidth;
                int cellZ = current / this.cellWidth;
                for (int direction = 0; direction < CELL_NEIGHBOR_X.length; direction++) {
                    int neighborX = cellX + CELL_NEIGHBOR_X[direction];
                    int neighborZ = cellZ + CELL_NEIGHBOR_Z[direction];
                    if (!canEnqueueIslandNeighbor(current, neighborX, neighborZ)) continue;
                    int neighbor = neighborZ * this.cellWidth + neighborX;
                    this.islandIds[neighbor] = componentId;
                    queue[write++] = neighbor;
                }
            }
            Arrays.sort(componentHeights, 0, write);
            int representativeHeight = componentHeights[(write - 1) / 2];
            for (int index = 0; index < write; index++) {
                this.islandHeights[queue[index]] = representativeHeight;
            }
            componentId++;
        }
    }

    private boolean canEnqueueIslandNeighbor(int current, int cellX, int cellZ) {
        int cellHeight = this.cells.length / this.cellWidth;
        if (cellX < 0 || cellX >= this.cellWidth || cellZ < 0 || cellZ >= cellHeight) {
            return false;
        }
        int neighbor = cellZ * this.cellWidth + cellX;
        return this.islandIds[neighbor] < 0
            && canShareBoundaryShade(this.cells[current], this.cells[neighbor]);
    }

    private void seedLandBoundaries() {
        int cellHeight = this.cells.length / this.cellWidth;
        for (int cellZ = 0; cellZ < cellHeight; cellZ++) {
            for (int cellX = 0; cellX < this.cellWidth; cellX++) {
                int cellIndex = cellZ * this.cellWidth + cellX;
                TradeMapRenderCell cell = this.cells[cellIndex];
                if (!cell.isLand()) continue;
                if (isBoundaryOnCurrentSide(cell, cellAt(cellX, cellZ - 1))) {
                    seedHorizontalEdge(cellX, cellZ, false);
                }
                if (isBoundaryOnCurrentSide(cell, cellAt(cellX, cellZ + 1))) {
                    seedHorizontalEdge(cellX, cellZ, true);
                }
                if (isBoundaryOnCurrentSide(cell, cellAt(cellX - 1, cellZ))) {
                    seedVerticalEdge(cellX, cellZ, false);
                }
                if (isBoundaryOnCurrentSide(cell, cellAt(cellX + 1, cellZ))) {
                    seedVerticalEdge(cellX, cellZ, true);
                }
            }
        }
    }

    private void seedHorizontalEdge(int cellX, int cellZ, boolean south) {
        int pixelZ = cellZ * this.cellPixels + (south ? this.cellPixels - 1 : 0);
        int startX = cellX * this.cellPixels;
        int row = pixelZ * this.rasterWidth;
        for (int pixelX = 0; pixelX < this.cellPixels; pixelX++) {
            this.boundaryDistances[row + startX + pixelX] = 1;
        }
    }

    private void seedVerticalEdge(int cellX, int cellZ, boolean east) {
        int pixelX = cellX * this.cellPixels + (east ? this.cellPixels - 1 : 0);
        int startZ = cellZ * this.cellPixels;
        for (int pixelZ = 0; pixelZ < this.cellPixels; pixelZ++) {
            this.boundaryDistances[(startZ + pixelZ) * this.rasterWidth + pixelX] = 1;
        }
    }

    private void spreadBoundaryDistances() {
        int[] queue = new int[this.boundaryDistances.length];
        int read = 0;
        int write = 0;
        for (int index = 0; index < this.boundaryDistances.length; index++) {
            if (this.boundaryDistances[index] == 1) queue[write++] = index;
        }
        while (read < write) {
            int index = queue[read++];
            int distance = Byte.toUnsignedInt(this.boundaryDistances[index]);
            if (distance >= TradeMapLandBoundaryShading.MAX_SHADED_DISTANCE) continue;
            int pixelX = index % this.rasterWidth;
            int pixelZ = index / this.rasterWidth;
            int owner = ownerCell(index);
            for (int direction = 0; direction < NEIGHBOR_X.length; direction++) {
                int nextX = pixelX + NEIGHBOR_X[direction];
                int nextZ = pixelZ + NEIGHBOR_Z[direction];
                if (nextX < 0 || nextX >= this.rasterWidth
                    || nextZ < 0 || nextZ >= this.rasterHeight) continue;
                int nextIndex = rasterIndex(nextX, nextZ);
                if (this.boundaryDistances[nextIndex] != 0 || !this.landPixels[nextIndex]
                    || !canShareBoundaryShade(this.cells[owner],
                        this.cells[ownerCell(nextIndex)])) continue;
                this.boundaryDistances[nextIndex] = (byte) (distance + 1);
                queue[write++] = nextIndex;
            }
        }
    }

    private void buildRelief() {
        for (int pixelZ = 0; pixelZ < this.rasterHeight; pixelZ++) {
            for (int pixelX = 0; pixelX < this.rasterWidth; pixelX++) {
                int targetIndex = rasterIndex(pixelX, pixelZ);
                TradeMapRenderCell target = this.cells[ownerCell(targetIndex)];
                for (int depth = 1; depth <= TradeMapIslandRelief.DEPTH_PIXELS; depth++) {
                    int sourceZ = pixelZ - depth;
                    if (sourceZ < 0) break;
                    int sourceIndex = rasterIndex(pixelX, sourceZ);
                    int sourceOwner = ownerCell(sourceIndex);
                    if (!canProjectOver(this.cells[sourceOwner], target)) continue;
                    this.reliefDepths[targetIndex] = (byte) depth;
                    this.reliefSourceCells[targetIndex] = (short) sourceOwner;
                    break;
                }
            }
        }
    }

    private void buildReliefOutlines() {
        for (int pixelZ = 0; pixelZ < this.rasterHeight; pixelZ++) {
            for (int pixelX = 0; pixelX < this.rasterWidth; pixelX++) {
                int index = rasterIndex(pixelX, pixelZ);
                int sourceOwner = this.reliefSourceCells[index];
                if (sourceOwner == NO_PROJECTED_SOURCE) continue;
                TradeMapRenderCell source = this.cells[sourceOwner];
                this.reliefOutlines[index] = isExposedReliefEdge(source, pixelX - 1, pixelZ)
                    || isExposedReliefEdge(source, pixelX + 1, pixelZ)
                    || isExposedReliefEdge(source, pixelX, pixelZ + 1);
            }
        }
    }

    private void buildHeightShadows(int lodFactor) {
        for (int sourceZ = 0; sourceZ < this.rasterHeight; sourceZ++) {
            for (int sourceX = 0; sourceX < this.rasterWidth; sourceX++) {
                int sourceIndex = rasterIndex(sourceX, sourceZ);
                int sourceOwner = ownerCell(sourceIndex);
                TradeMapRenderCell source = this.cells[sourceOwner];
                if (!isSouthFacingLandEdge(source, sourceX, sourceZ)) continue;
                int sourceIslandHeight = this.islandHeights[sourceOwner];
                int extension = TradeMapHeightShadow.offsetPixels(
                    sourceIslandHeight, lodFactor);
                for (int depth = 1; depth <= extension; depth++) {
                    int targetZ = sourceZ + TradeMapIslandRelief.DEPTH_PIXELS + depth;
                    if (targetZ >= this.rasterHeight) break;
                    int targetIndex = rasterIndex(sourceX, targetZ);
                    int targetOwner = ownerCell(targetIndex);
                    TradeMapRenderCell target = this.cells[targetOwner];
                    if (target.isLand()
                        && sourceIslandHeight <= this.islandHeights[targetOwner]) {
                        continue;
                    }
                    int existingOwner = this.heightShadowSourceCells[targetIndex];
                    if (existingOwner == NO_PROJECTED_SOURCE
                        || sourceIslandHeight > this.islandHeights[existingOwner]) {
                        this.heightShadowSourceCells[targetIndex] = (short) sourceOwner;
                    }
                }
            }
        }
    }

    private boolean isSouthFacingLandEdge(TradeMapRenderCell source,
                                          int pixelX, int pixelZ) {
        if (!source.isLand()) return false;
        int southZ = pixelZ + 1;
        if (southZ >= this.rasterHeight) return true;
        int sourceOwner = ownerCell(rasterIndex(pixelX, pixelZ));
        int southOwner = ownerCell(rasterIndex(pixelX, southZ));
        TradeMapRenderCell south = this.cells[southOwner];
        return !south.isLand() || this.islandIds[sourceOwner] != this.islandIds[southOwner]
            && this.islandHeights[sourceOwner] > this.islandHeights[southOwner];
    }

    private boolean isExposedReliefEdge(TradeMapRenderCell source, int pixelX, int pixelZ) {
        if (pixelX < 0 || pixelX >= this.rasterWidth
            || pixelZ < 0 || pixelZ >= this.rasterHeight) return true;
        int targetIndex = rasterIndex(pixelX, pixelZ);
        if (this.reliefSourceCells[targetIndex] != NO_PROJECTED_SOURCE) return false;
        TradeMapRenderCell target = this.cells[ownerCell(targetIndex)];
        return !target.isLand() || definitelyHigher(source, target);
    }

    private boolean isBoundaryOnCurrentSide(TradeMapRenderCell current,
                                            TradeMapRenderCell neighbor) {
        return !neighbor.isLand() || definitelyHigher(current, neighbor);
    }

    private boolean canShareBoundaryShade(TradeMapRenderCell first,
                                          TradeMapRenderCell second) {
        return first.isLand() && second.isLand()
            && !definitelyHigher(first, second) && !definitelyHigher(second, first);
    }

    private boolean canProjectOver(TradeMapRenderCell source, TradeMapRenderCell target) {
        return source.isLand() && (!target.isLand() || definitelyHigher(source, target));
    }

    private static boolean definitelyHigher(TradeMapRenderCell first,
                                            TradeMapRenderCell second) {
        return first.isLand() && second.isLand()
            && first.minimumHeight() != TradeMapSample.NO_SURFACE
            && second.maximumHeight() != TradeMapSample.NO_SURFACE
            && (long) first.minimumHeight() - second.maximumHeight()
                > TradeMapHeightShading.CLIFF_THRESHOLD_BLOCKS;
    }

    private TradeMapRenderCell cellAt(int cellX, int cellZ) {
        int cellHeight = this.cells.length / this.cellWidth;
        if (cellX < 0 || cellX >= this.cellWidth || cellZ < 0 || cellZ >= cellHeight) {
            return TradeMapRenderCell.withoutSurface(TradeMapFillRegion.UNEXPLORED);
        }
        return this.cells[cellZ * this.cellWidth + cellX];
    }
}
