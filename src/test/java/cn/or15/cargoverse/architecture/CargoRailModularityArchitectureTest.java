package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoRailModularityArchitectureTest {
    @Test
    void managerRemainsALifecycleOrchestrator() throws Exception {
        Path blockEntities = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String manager = Files.readString(blockEntities.resolve("CargoRailManager.java"));
        for (String implementationMethod : List.of(
            "void rebuildAffectedComponents(", "void restorePersistentAttachments(",
            "void captureNearestInterfaces(", "boolean applyRailCenterOfMass(",
            "Projection projectInterface("
        )) {
            assertFalse(manager.contains(implementationMethod),
                "CargoRailManager absorbed implementation responsibility: " + implementationMethod);
        }
        for (String module : List.of(
            "CargoRailLevelRuntime.java", "CargoRailGroupController.java",
            "CargoRailMotionController.java", "CargoRailPhysics.java", "CargoRailTypes.java",
            "CargoRailTopologyRuntime.java"
        )) {
            assertTrue(Files.isRegularFile(blockEntities.resolve(module)), "Missing rail module: " + module);
        }
    }
}
