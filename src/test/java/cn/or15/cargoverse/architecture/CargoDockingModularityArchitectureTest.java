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
        assertTrue(groups.contains("static void removeIfEmpty("));
        String removal = groups.substring(groups.indexOf("static CargoDockingGroupKey removed("),
            groups.indexOf("static void removeIfEmpty("));
        assertTrue(removal.contains("runtimeIfPresent(level, key)"));
        assertFalse(removal.contains("runtime(level, key)"),
            "Port removal must not create a group runtime");

        String port = Files.readString(root.resolve("CargoDockingPortBlockEntity.java"));
        int unregister = port.indexOf("unregisterPort(this.level, this.worldPosition)");
        int removeIfEmpty = port.indexOf("CargoDockingConnectorGroupManager.removeIfEmpty(", unregister);
        assertTrue(unregister >= 0 && removeIfEmpty > unregister,
            "Empty runtime cleanup must happen after index unregistration");

        int membersStart = index.indexOf("static List<CargoDockingPortBlockEntity> members(");
        int nearbyStart = index.indexOf("static List<CargoDockingPortBlockEntity> nearby(");
        String memberLookup = index.substring(membersStart, nearbyStart);
        assertFalse(memberLookup.contains("computeIfAbsent"),
            "Read-only membership lookup must not recreate a level index");
        for (String module : List.of("CargoDockingGeometry.java", "CargoDockingConstraintFactory.java",
            "CargoDockingConstraintSmoother.java", "CargoDockingGroupKey.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing docking module: " + module);
        }
    }
}
