package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapRasterSnapshotTest {
    @Test
    void remainsImmutableAfterTheLiveStoreChanges(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory, 37L);
        store.put(0, 0, new TradeMapSample(TradeMapFillRegion.LAND, 80,
            TradeMapClimate.quantize(0.72F),
            TradeMapClimate.quantize(0.91F), TradeMapPrecipitation.SNOW));
        TradeMapRasterSnapshot snapshot = TradeMapRasterSnapshot.capture(store, 0, 0, 0, 5L);

        store.put(0, 0, new TradeMapSample(TradeMapFillRegion.WATER, 62));

        assertEquals(TradeMapFillRegion.LAND, snapshot.regionAt(0, 0));
        assertEquals(80, snapshot.heightAt(0, 0));
        assertEquals(3, TradeMapClimate.band(snapshot.temperatureAt(0, 0)));
        assertEquals(4, TradeMapClimate.band(snapshot.downfallAt(0, 0)));
        assertEquals(TradeMapPrecipitation.SNOW, snapshot.precipitationAt(0, 0));
        assertEquals(37L, snapshot.placementSeed());
        assertEquals(5L, snapshot.revisionStamp());
    }

    @Test
    void copiesNeighborSamplesAcrossNegativeTileBoundaries(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory, 11L);
        store.put(-TradeMapTile.SAMPLE_BLOCKS, -TradeMapTile.SAMPLE_BLOCKS,
            new TradeMapSample(TradeMapFillRegion.LAVA, 15));
        store.put(0, 0, new TradeMapSample(TradeMapFillRegion.LAND, 100));

        TradeMapRasterSnapshot snapshot = TradeMapRasterSnapshot.capture(store, 0, 0, 1, 9L);

        assertEquals(TradeMapFillRegion.LAVA, snapshot.regionAt(-1, -1));
        assertEquals(15, snapshot.heightAt(-1, -1));
        assertEquals(TradeMapFillRegion.LAND, snapshot.regionAt(0, 0));
        assertEquals(100, snapshot.aggregate(0, 0, 1).displayHeight());
    }
}
