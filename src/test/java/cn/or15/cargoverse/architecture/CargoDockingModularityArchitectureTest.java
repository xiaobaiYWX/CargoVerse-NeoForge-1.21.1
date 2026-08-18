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
        assertTrue(groups.contains("CargoDockingPortIndex.owningGroup("));
        assertFalse(groups.contains("findOwningGroup("));
        assertFalse(groups.contains("runtimes.entrySet().stream()"),
            "Passive port ownership must use the reverse index");
        assertTrue(index.contains("owningGroupByPassivePort"));
        assertTrue(index.contains("supportOwnerByPassivePort"));
        assertTrue(groups.contains("static void removeIfEmpty("));
        String removal = groups.substring(groups.indexOf("static CargoDockingGroupKey removed("),
            groups.indexOf("static void removeIfEmpty("));
        assertTrue(removal.contains("runtimeIfPresent(level, key)"));
        assertFalse(removal.contains("runtime(level, key)"),
            "Port removal must not create a group runtime");

        String port = Files.readString(root.resolve("CargoDockingPortBlockEntity.java"));
        int unregister = port.indexOf("CargoDockingPortIndex.unregister(this.level, this.worldPosition)");
        int removeIfEmpty = port.indexOf("CargoDockingConnectorGroupManager.removeIfEmpty(", unregister);
        assertTrue(unregister >= 0 && removeIfEmpty > unregister,
            "Empty runtime cleanup must happen after index unregistration");

        int membersStart = index.indexOf("static List<CargoDockingPortBlockEntity> members(");
        int nearbyStart = index.indexOf("static List<CargoDockingPortBlockEntity> nearby(");
        String memberLookup = index.substring(membersStart, nearbyStart);
        assertFalse(memberLookup.contains("computeIfAbsent"),
            "Read-only membership lookup must not recreate a level index");
        assertTrue(port.lines().count() <= 300, "Docking port block entity became a monolith again");
        assertTrue(port.contains("this.stateMachine.tick(serverLevel)"));
        assertTrue(port.contains("this.pairingService.setDock(other)"));
        assertTrue(port.contains("CargoDockingPortPersistence.write("));
        assertTrue(port.contains("this.restorer.process(level)")
                && port.contains("this.restorer.scheduleAfterRegistration(server)"),
            "Persisted constraints must get an eager safe restore attempt before the next physics step");
        assertFalse(port.contains("FixedConstraintHandle") || port.contains("searchTicksRemaining"),
            "Docking port facade owns extracted runtime state");
        for (String module : List.of("CargoDockingGeometry.java", "CargoDockingConstraintFactory.java",
            "CargoDockingConstraintSmoother.java", "CargoDockingGroupKey.java",
            "CargoDockingStateMachine.java", "CargoDockingPairingService.java",
            "CargoDockingConstraintController.java", "CargoDockingGroupInventory.java",
            "CargoDockingPortPersistence.java", "CargoDockingSupportValidator.java",
            "CargoDockingSupportSnapshot.java", "CargoDockingCapacity.java",
            "CargoDockingLoadMonitor.java", "CargoDockingPhysicsMonitor.java",
            "CargoDockingPhysicsEvents.java", "CargoDockingEndpointIdentity.java",
            "CargoDockingRestorer.java", "CargoDockingPortVisualController.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing docking module: " + module);
        }
        String endpoint = Files.readString(root.resolve("CargoDockingEndpointIdentity.java"));
        assertTrue(endpoint.contains("getEmbeddedLevelAccessor()"),
            "Persisted Sable endpoints must resolve through local plot storage, not backing chunk visibility");
        assertFalse(endpoint.contains("level.getBlockEntity(absolute)"));
        String restorer = Files.readString(root.resolve("CargoDockingRestorer.java"));
        assertTrue(restorer.contains("level.getServer().execute("));
        assertTrue(restorer.contains("level.getBlockEntity(this.connector.getBlockPos()) == this.connector"));
        assertFalse(port.contains("getJointImpulses("),
            "Solver impulse sampling must stay out of the block-entity tick facade");
        String monitor = Files.readString(root.resolve("CargoDockingLoadMonitor.java"));
        assertTrue(monitor.contains("getJointImpulses("));
        assertTrue(monitor.contains("CargoDockingCapacity.evaluateInto("));
        assertTrue(groups.contains("ACTIVE_LOAD_TARGETS"));
        assertTrue(groups.contains("QUEUED_BREAKS_BY_LEVEL"));
        assertFalse(groups.contains("Set.copyOf(active)"));
        assertFalse(groups.contains("List.copyOf(targets)"));
        assertTrue(monitor.indexOf("new Vector3d()") < monitor.indexOf("for (CargoDockingConnectorGroupManager.LoadTarget"));
        String supportValidator = Files.readString(root.resolve("CargoDockingSupportValidator.java"));
        assertTrue(supportValidator.contains("retainedMatches"));
        assertTrue(supportValidator.contains("unmatchedConnectors"));
        String pairing = Files.readString(root.resolve("CargoDockingPairingService.java"));
        String restore = pairing.substring(pairing.indexOf("boolean restore("),
            pairing.indexOf("CargoDockingEndpointIdentity restoreIdentity("));
        assertTrue(restore.contains("CargoDockingConnectorGroupManager.canPair("));
        assertTrue(restore.contains("CargoDockingPortIndex.supportOwner("));
        assertTrue(restore.contains("directionsOpposed("));
        assertTrue(restore.contains("tipsWithin("));
        String stateMachine = Files.readString(root.resolve("CargoDockingStateMachine.java"));
        int logicalPeer = stateMachine.indexOf("if (this.pairing.hasLogicalPeer())");
        int normalSearch = stateMachine.indexOf("if (this.isMagnetPowered())");
        assertTrue(logicalPeer >= 0 && normalSearch > logicalPeer,
            "Logical docking recovery must run before ordinary target search");
    }
}
