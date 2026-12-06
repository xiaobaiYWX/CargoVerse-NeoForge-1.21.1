package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapRasterMasksTest {
    private static final int CELL_PIXELS = 4;

    @Test
    void createsConnectedThreePixelLandBoundaryFromSeeds() {
        TradeMapRenderCell[][] cells = landGrid(5, 5, 64);
        cells[1][1] = water();
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertEquals(1, boundary(masks, 8, 4));
        assertEquals(2, boundary(masks, 9, 5));
        assertEquals(3, boundary(masks, 10, 6));
        assertEquals(0, boundary(masks, 11, 7));
    }

    @Test
    void shadesOnlyHigherSideOfDefiniteHeightGap() {
        TradeMapRenderCell[][] cells = landGrid(3, 3, 60);
        cells[1][1] = land(120);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertEquals(1, boundary(masks, 4, 5));
        assertEquals(0, boundary(masks, 3, 5));
    }

    @Test
    void doesNotSplitOverlappingLodHeightRanges() {
        TradeMapRenderCell[][] cells = landGrid(3, 3, 60);
        cells[1][1] = new TradeMapRenderCell(TradeMapFillRegion.LAND, 120, 40, 140);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertEquals(0, boundary(masks, 4, 5));
    }

    @Test
    void precomputesFivePixelSouthReliefAndItsOutline() {
        TradeMapRenderCell[][] cells = filledGrid(4, 5, TradeMapFillRegion.VOID);
        cells[1][1] = land(100);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        for (int depth = 1; depth <= 5; depth++) {
            int index = masks.rasterIndex(5, 7 + depth);
            assertEquals(depth, masks.reliefDepth(index));
        }
        int bottom = masks.rasterIndex(5, 12);
        assertTrue(masks.reliefOutline(bottom));
        assertFalse(masks.reliefOutline(masks.rasterIndex(5, 9)));
        assertEquals(0, masks.reliefDepth(masks.rasterIndex(5, 13)));
    }

    @Test
    void projectsHeightShadowSouthAndAllowsItToCoverLowerLand() {
        TradeMapRenderCell[][] cells = filledGrid(4, 6, TradeMapFillRegion.VOID);
        cells[1][1] = land(128);
        cells[3][1] = land(80);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        int highSource = masks.ownerCell(masks.rasterIndex(5, 7));
        int target = masks.rasterIndex(5, 13);
        assertEquals(highSource, masks.heightShadowSourceCell(target));
        assertEquals(highSource,
            masks.heightShadowSourceCell(masks.rasterIndex(5, 16)));
    }

    @Test
    void projectsTheMinimumGroundShadowButDoesNotDarkenEqualHeightLand() {
        TradeMapRenderCell[][] cells = filledGrid(4, 6, TradeMapFillRegion.VOID);
        cells[1][1] = land(64);
        cells[1][2] = land(128);
        cells[3][2] = land(128);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(5, 13)) >= 0);
        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(5, 17)) >= 0);
        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(5, 18)));
        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(9, 13)));
    }

    @Test
    void extrudesOnlyTheSouthEdgeInsteadOfOffsettingEveryLandPixel() {
        TradeMapRenderCell[][] cells = filledGrid(4, 6, TradeMapFillRegion.VOID);
        cells[1][1] = land(128);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(5, 8)));
        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(5, 13)) >= 0);
        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(5, 21)) >= 0);
        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(5, 22)));
    }

    @Test
    void usesOneMedianHeightForTheWholeConnectedIslandEdge() {
        TradeMapRenderCell[][] cells = filledGrid(5, 7, TradeMapFillRegion.VOID);
        cells[1][1] = land(128);
        cells[1][2] = land(144);
        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells, CELL_PIXELS);

        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(5, 21)) >= 0);
        assertTrue(masks.heightShadowSourceCell(masks.rasterIndex(9, 21)) >= 0);
        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(5, 22)));
        assertEquals(-1, masks.heightShadowSourceCell(masks.rasterIndex(9, 22)));
    }

    private static int boundary(TradeMapRasterMasks masks, int pixelX, int pixelZ) {
        return masks.boundaryDistance(masks.rasterIndex(pixelX, pixelZ));
    }

    private static TradeMapRenderCell[][] landGrid(int width, int height, int surfaceY) {
        TradeMapRenderCell[][] cells = new TradeMapRenderCell[height][width];
        for (TradeMapRenderCell[] row : cells) Arrays.fill(row, land(surfaceY));
        return cells;
    }

    private static TradeMapRenderCell[][] filledGrid(int width, int height,
                                                     TradeMapFillRegion region) {
        TradeMapRenderCell[][] cells = new TradeMapRenderCell[height][width];
        for (TradeMapRenderCell[] row : cells) {
            Arrays.fill(row, TradeMapRenderCell.withoutSurface(region));
        }
        return cells;
    }

    private static TradeMapRenderCell land(int height) {
        return new TradeMapRenderCell(TradeMapFillRegion.LAND, height, height, height);
    }

    private static TradeMapRenderCell water() {
        return new TradeMapRenderCell(TradeMapFillRegion.WATER, 63, 63, 63);
    }
}
