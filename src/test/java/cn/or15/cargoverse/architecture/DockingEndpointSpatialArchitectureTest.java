package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockingEndpointSpatialArchitectureTest {
    @Test
    void endpointIndexesUseLifecycleRegistrationAndSharedBudgetedMovement() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String ordinaryState = Files.readString(root.resolve("CargoDockingStateMachine.java"));
        String heavyPoint = Files.readString(root.resolve("HeavyConnectionPointBlockEntity.java"));
        String ordinaryIndex = Files.readString(root.resolve("CargoDockingPortIndex.java"));
        String heavyIndex = Files.readString(root.resolve("RotaryDockingPortIndex.java"));

        assertFalse(ordinaryState.contains("CargoDockingPortIndex.register("),
            "Ordinary ports must not update their spatial index from every BE tick");
        assertFalse(heavyPoint.contains("public void tick()"),
            "Passive heavy points need no per-tick spatial registration");
        assertTrue(ordinaryIndex.contains("DockingEndpointSpatialTracker<BlockPos>"));
        assertTrue(heavyIndex.contains(
            "DockingEndpointSpatialTracker<RotaryDockingEndpointIdentity>"));
        assertTrue(ordinaryIndex.contains("refreshBudget(level.getGameTime()"));
        assertTrue(heavyIndex.contains("refreshBudget(level.getGameTime()"));
        assertFalse(ordinaryIndex.contains("static void refreshMovement("));
        assertFalse(heavyIndex.contains("static void refreshMovement("));
    }

    @Test
    void connectedHeavyEndpointUsesTheResolvedBlockEntityCache() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String identity = Files.readString(root.resolve("RotaryDockingEndpointIdentity.java"));
        String pairing = Files.readString(root.resolve("RotaryDockingPairingService.java"));

        assertFalse(identity.contains("this.equals(from(point))"),
            "Resolution already addresses the endpoint through its structure-local identity");
        assertTrue(pairing.contains("private HeavyConnectionPointBlockEntity resolvedPoint"));
        assertTrue(pairing.contains("!this.resolvedPoint.isRemoved()"));
        assertTrue(pairing.contains("this.resolveTracked(level, identity)"));
    }
}
