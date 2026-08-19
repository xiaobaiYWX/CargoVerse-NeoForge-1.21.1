package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreightMagnetIndexArchitectureTest {
    @Test
    void magnetQueriesUseIncrementalSpatialAndRelationshipIndexes() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String index = Files.readString(root.resolve("FreightMagnetIndex.java"));
        String magnet = Files.readString(root.resolve("FreightMagnetBlockEntity.java"));

        assertFalse(index.contains("List<FreightMagnetBlockEntity> all("),
            "Freight magnet full-level enumeration returned");
        for (String state : new String[]{"peerByMagnet",
            "referencesByTarget", "docksByStructures", "structurePairByMagnet"}) {
            assertTrue(index.contains("private final Map") && index.contains(state),
                "Missing incremental freight magnet index: " + state);
        }
        assertTrue(index.contains("record StructurePair("));
        assertTrue(index.contains("DockingEndpointSpatialTracker<BlockPos>"));
        assertTrue(index.contains("refreshBudget(level.getGameTime()"));
        assertTrue(magnet.contains("FreightMagnetIndex.nearby(level, this, FreightMagnetGeometry.SEARCH_RANGE)"));
        assertTrue(magnet.contains("FreightMagnetIndex.recordPair(serverLevel, this, other)"));
        assertFalse(magnet.contains("FreightMagnetIndex.all("));
        assertTrue(magnet.contains("!magnet.spatialIndexed"),
            "Freight magnets must retry registration only until Sable identity is available");

        int clearReferences = magnet.indexOf("FreightMagnetIndex.clearReferencesTo(");
        int unregister = magnet.indexOf("FreightMagnetIndex.unregister(", clearReferences);
        assertTrue(clearReferences >= 0 && unregister > clearReferences,
            "Reverse references must be cleared before removing the source index entry");
    }
}
