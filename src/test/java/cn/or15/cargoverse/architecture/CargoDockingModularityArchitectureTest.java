package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingModularityArchitectureTest {
    @Test
    void dockingUsesIncrementalIndexesAndDedicatedPhysicsModules() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String index = Files.readString(root.resolve("CargoDockingPortIndex.java"));
        assertFalse(index.contains("static List<CargoDockingPortBlockEntity> all("));
        assertFalse(index.contains("byGlobalChunk.clear()"));
        String groups = Files.readString(root.resolve("CargoDockingConnectorGroupManager.java"));
        assertFalse(groups.contains("CargoDockingPortIndex.all("));
        assertTrue(groups.contains("CargoDockingPortIndex.members("));
        for (String module : List.of("CargoDockingGeometry.java", "CargoDockingConstraintFactory.java",
            "CargoDockingConstraintSmoother.java", "CargoDockingGroupKey.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing docking module: " + module);
        }
    }
}
