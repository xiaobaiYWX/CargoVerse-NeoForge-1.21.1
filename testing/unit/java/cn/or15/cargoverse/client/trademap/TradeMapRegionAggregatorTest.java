package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapRegionAggregatorTest {
    @Test
    void preservesUnexploredWhenItCoversHalfTheFixedCell() {
        assertEquals(TradeMapFillRegion.UNEXPLORED, aggregate(8, 0, 0, 0, 8));
    }

    @Test
    void preservesSmallLandAndLavaRegionsAtMapLod() {
        assertEquals(TradeMapFillRegion.LAND, aggregate(0, 6, 6, 0, 4));
        assertEquals(TradeMapFillRegion.LAVA, aggregate(0, 7, 7, 2, 0));
    }

    @Test
    void usesDominantNavigableRegionOtherwise() {
        assertEquals(TradeMapFillRegion.WATER, aggregate(0, 3, 10, 1, 2));
        assertEquals(TradeMapFillRegion.VOID, aggregate(0, 11, 3, 1, 1));
    }

    @Test
    void aggregatesFixedCellAcrossTileBoundary(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory);
        for (int sampleZ = 0; sampleZ < 2; sampleZ++) {
            for (int sampleX = TradeMapTile.SIZE - 1; sampleX <= TradeMapTile.SIZE; sampleX++) {
                store.put(sampleX * TradeMapTile.SAMPLE_BLOCKS,
                    sampleZ * TradeMapTile.SAMPLE_BLOCKS,
                    new TradeMapSample(TradeMapFillRegion.WATER, 63));
            }
        }

        assertEquals(TradeMapFillRegion.WATER, TradeMapRegionAggregator.aggregate(store,
            TradeMapTile.SIZE - 1, 0, 2));
    }

    @Test
    void keepsMedianAndRangeOfLandHeightsForRendering(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory);
        int[] heights = {20, 200, 100, 110};
        int index = 0;
        for (int sampleZ = 0; sampleZ < 2; sampleZ++) {
            for (int sampleX = 0; sampleX < 2; sampleX++) {
                store.put(sampleX * TradeMapTile.SAMPLE_BLOCKS,
                    sampleZ * TradeMapTile.SAMPLE_BLOCKS,
                    new TradeMapSample(TradeMapFillRegion.LAND, heights[index++]));
            }
        }

        TradeMapRenderCell cell = TradeMapRegionAggregator.aggregateForRender(store, 0, 0, 2);
        assertEquals(TradeMapFillRegion.LAND, cell.region());
        assertEquals(100, cell.displayHeight());
        assertEquals(20, cell.minimumHeight());
        assertEquals(200, cell.maximumHeight());
    }

    private static TradeMapFillRegion aggregate(
        int unexplored, int voidCount, int water, int lava, int land
    ) {
        int[] counts = new int[TradeMapFillRegion.values().length];
        counts[TradeMapFillRegion.UNEXPLORED.ordinal()] = unexplored;
        counts[TradeMapFillRegion.VOID.ordinal()] = voidCount;
        counts[TradeMapFillRegion.WATER.ordinal()] = water;
        counts[TradeMapFillRegion.LAVA.ordinal()] = lava;
        counts[TradeMapFillRegion.LAND.ordinal()] = land;
        return TradeMapRegionAggregator.aggregateCounts(counts);
    }
}
