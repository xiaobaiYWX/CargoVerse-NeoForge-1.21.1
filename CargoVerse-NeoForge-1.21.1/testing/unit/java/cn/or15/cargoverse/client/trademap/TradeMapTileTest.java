package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapTileTest {
    @Test
    void restoresAllFiveSemanticRegions() throws Exception {
        TradeMapTile tile = new TradeMapTile(-2, 5);
        TradeMapFillRegion[] regions = TradeMapFillRegion.values();
        for (int i = 0; i < regions.length; i++) {
            int height = regions[i] == TradeMapFillRegion.UNEXPLORED
                || regions[i] == TradeMapFillRegion.VOID
                ? TradeMapSample.NO_SURFACE : 40 + i;
            tile.set(i, i, new TradeMapSample(regions[i], height, 1000 + i, 2000 + i,
                i % 2 == 0 ? TradeMapPrecipitation.SNOW : TradeMapPrecipitation.NONE));
        }
        assertTrue(tile.dirty());

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        tile.write(new DataOutputStream(bytes));
        TradeMapTile restored = TradeMapTile.read(new DataInputStream(
            new ByteArrayInputStream(bytes.toByteArray())));

        assertEquals(-2, restored.tileX());
        assertEquals(5, restored.tileZ());
        for (int i = 0; i < regions.length; i++) {
            assertEquals(regions[i], restored.get(i, i).region());
            if (regions[i] != TradeMapFillRegion.UNEXPLORED) {
                assertEquals(1000 + i, restored.get(i, i).temperature());
                assertEquals(2000 + i, restored.get(i, i).downfall());
                assertEquals(i % 2 == 0 ? TradeMapPrecipitation.SNOW
                    : TradeMapPrecipitation.NONE, restored.get(i, i).precipitation());
            }
        }
        assertFalse(restored.dirty());
    }

    @Test
    void unexploredAndVoidNeverExposeSurfaceHeight() {
        assertEquals(TradeMapSample.NO_SURFACE, new TradeMapSample(
            TradeMapFillRegion.UNEXPLORED, 99).surfaceY());
        assertEquals(TradeMapSample.NO_SURFACE, new TradeMapSample(
            TradeMapFillRegion.VOID, 99).surfaceY());
    }

    @Test
    void clearsDevelopmentCacheWhenFormatVersionChanges(@TempDir Path directory) throws Exception {
        Files.createDirectories(directory);
        Files.writeString(directory.resolve("cache.version"), "1");
        Files.writeString(directory.resolve("stale.cvmap"), "old");

        new TradeMapStore(directory);

        assertFalse(Files.exists(directory.resolve("stale.cvmap")));
        assertEquals("7", Files.readString(directory.resolve("cache.version")));
    }

    @Test
    void changesRenderRevisionWhenCurrentOrAdjacentTileChanges(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory);
        long empty = store.renderNeighborhoodRevision(0, 0);

        store.put(0, 0, new TradeMapSample(TradeMapFillRegion.LAND, 72));
        long currentChanged = store.renderNeighborhoodRevision(0, 0);
        assertNotEquals(empty, currentChanged);

        store.put(TradeMapTile.WORLD_BLOCKS, 0,
            new TradeMapSample(TradeMapFillRegion.WATER, 63));
        assertNotEquals(currentChanged, store.renderNeighborhoodRevision(0, 0));
    }

    @Test
    void evictsLeastRecentlyUsedTilesAfterPersistingDirtyData(
        @TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory, 17L, 2, 4);
        TradeMapSample first = new TradeMapSample(TradeMapFillRegion.LAND, 91);
        store.put(0, 0, first);
        store.put(TradeMapTile.WORLD_BLOCKS, 0,
            new TradeMapSample(TradeMapFillRegion.WATER, 63));
        store.put(TradeMapTile.WORLD_BLOCKS * 2, 0,
            new TradeMapSample(TradeMapFillRegion.LAVA, 40));

        assertTrue(store.loadedTileCount() <= 2);
        assertEquals(first, store.sample(0, 0));
        assertTrue(store.loadedTileCount() <= 2);
    }

    @Test
    void boundsNegativeLookupCache(@TempDir Path directory) {
        TradeMapStore store = new TradeMapStore(directory, 23L, 2, 3);
        for (int tileX = 0; tileX < 20; tileX++) {
            store.sample(tileX * TradeMapTile.SIZE, 0);
        }
        assertTrue(store.knownMissingTileCount() <= 3);
    }
}
