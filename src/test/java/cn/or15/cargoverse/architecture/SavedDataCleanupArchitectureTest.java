package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavedDataCleanupArchitectureTest {
    @Test
    void cleanupUsesBudgetedIndexesInsteadOfFullRepositorySnapshots() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String manager = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/maintenance/SavedDataCleanupManager.java"));
        assertFalse(manager.contains("repository.all()"));
        assertFalse(manager.contains("physicalIds()"));
        assertFalse(manager.contains("runtimeShipIds()"));
        assertTrue(manager.contains("cleanupCandidates(MAX_STATUS_CLEANUPS_PER_LEVEL)"));
        assertTrue(manager.contains("MAX_RUNTIME_ORPHAN_CHECKS_PER_LEVEL"));
        assertTrue(manager.contains("MAX_PHYSICAL_ORPHAN_CHECKS"));

        int expiredStart = manager.indexOf("private static int cleanupExpiredCargo(");
        int resolverStart = manager.indexOf("private static ServerLevel resolvePendingLevel(");
        assertTrue(expiredStart >= 0 && resolverStart > expiredStart);
        assertFalse(manager.substring(expiredStart, resolverStart).contains("getAllLevels()"),
            "Expired cargo removal must use its runtime dimension directly");
    }

    @Test
    void pendingRemovalPersistsItsDimensionAndDeprecationsStayVisible() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String boxes = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/cargo/CargoBoxSavedData.java"));
        assertTrue(boxes.contains("record PendingRemoval(long cargoBoxId, String dimensionId)"));
        assertTrue(boxes.contains("PendingRemovalEntries"));
        String build = Files.readString(root.resolve("build.gradle"));
        assertTrue(build.contains("-Xlint:deprecation"));
    }
}
