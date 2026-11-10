package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TradeMapSmallLandFilterTest {
    @Test
    void removesInteriorLandComponentsBelowVisibleThreshold() {
        TradeMapRenderCell[][] cells = filled(7, 7, TradeMapFillRegion.WATER);
        cells[3][2] = land();
        cells[3][3] = land();
        cells[3][4] = land();

        TradeMapSmallLandFilter.apply(cells);

        assertEquals(TradeMapFillRegion.WATER, cells[3][2].region());
        assertEquals(TradeMapFillRegion.WATER, cells[3][3].region());
        assertEquals(TradeMapFillRegion.WATER, cells[3][4].region());
    }

    @Test
    void keepsComponentsAtOrAboveVisibleThreshold() {
        TradeMapRenderCell[][] cells = filled(7, 7, TradeMapFillRegion.VOID);
        cells[3][2] = land();
        cells[3][3] = land();
        cells[3][4] = land();
        cells[4][3] = land();

        TradeMapSmallLandFilter.apply(cells);

        assertEquals(TradeMapFillRegion.LAND, cells[3][3].region());
    }

    @Test
    void keepsComponentsTouchingSnapshotEdge() {
        TradeMapRenderCell[][] cells = filled(5, 5, TradeMapFillRegion.WATER);
        cells[0][2] = land();

        TradeMapSmallLandFilter.apply(cells);

        assertEquals(TradeMapFillRegion.LAND, cells[0][2].region());
    }

    @Test
    void doesNotReplaceExploredLandWithUnexploredFill() {
        TradeMapRenderCell[][] cells = filled(5, 5, TradeMapFillRegion.UNEXPLORED);
        cells[2][2] = land();

        TradeMapSmallLandFilter.apply(cells);

        assertEquals(TradeMapFillRegion.LAND, cells[2][2].region());
    }

    private static TradeMapRenderCell[][] filled(int width, int height,
                                                  TradeMapFillRegion region) {
        TradeMapRenderCell[][] cells = new TradeMapRenderCell[height][width];
        for (TradeMapRenderCell[] row : cells) {
            Arrays.fill(row, TradeMapRenderCell.withoutSurface(region));
        }
        return cells;
    }

    private static TradeMapRenderCell land() {
        return new TradeMapRenderCell(TradeMapFillRegion.LAND, 80, 80, 80);
    }
}
