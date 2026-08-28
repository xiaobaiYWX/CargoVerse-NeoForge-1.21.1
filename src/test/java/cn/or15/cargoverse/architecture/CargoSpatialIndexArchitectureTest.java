package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpatialIndexArchitectureTest {
    @Test
    void physicalCargoIndexRemainsIncrementalAndBudgeted() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse");
        String index = CargoVerseTestKit.read(root.resolve("cargo/CargoSpatialIndex.java"));
        String repository = CargoVerseTestKit.read(root.resolve("cargo/CargoInstanceRepository.java"));
        String mod = CargoVerseTestKit.read(root.resolve("CargoVerseMod.java"));

        assertFalse(index.contains("entriesSnapshot()"), "Spatial index returned to full metadata enumeration");
        assertFalse(index.contains("cargoIdsByChunk.clear()"), "Spatial buckets are rebuilt wholesale");
        for (String state : new String[]{"cargoById", "chunkByCargoId", "cargoIdsByChunk", "movementQueue"}) {
            assertTrue(index.contains("private final") && index.contains(state),
                "Missing incremental spatial index state: " + state);
        }
        assertTrue(index.contains("INITIAL_BUILD_BUDGET_PER_TICK"));
        assertTrue(index.contains("MOVEMENT_POLL_BUDGET_PER_TICK"));
        assertTrue(index.contains("metadata.physicalEntriesAfter("));
        assertTrue(repository.contains("CargoSpatialIndex.upsert(level, asset.containerId(), asset.physical())"));
        assertTrue(repository.contains("CargoSpatialIndex.remove(level, asset.containerId())"));
        assertFalse(index.contains("List.copyOf(LEVEL_INDEXES.values())"),
            "Cargo removal must target its owning dimension index");
        assertFalse(index.contains("movementQueue.removeIf("),
            "Movement queue removal must remain constant-time");
        assertTrue(mod.contains("CargoInstanceRepository.tickSpatialIndexes(event.getServer())"));
    }
}
