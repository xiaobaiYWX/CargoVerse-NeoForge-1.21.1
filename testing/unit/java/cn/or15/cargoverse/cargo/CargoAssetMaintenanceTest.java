package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CargoAssetMaintenanceTest {
    @Test
    void dimensionResolutionNeverFallsBackToCallerOrOverworld() {
        assertEquals(Level.NETHER, CargoRemovalHelper.dimensionKey("minecraft:the_nether"));
        assertEquals("test:asset_world", CargoRemovalHelper.dimensionKey("test:asset_world").location().toString());
        assertNull(CargoRemovalHelper.dimensionKey(null));
        assertNull(CargoRemovalHelper.dimensionKey(""));
        assertNull(CargoRemovalHelper.dimensionKey("invalid dimension"));
    }

    @Test
    void validityChangesDoNotStartRetentionWhileLoadedAndOwnerOnline() {
        var data = new CargoContainerSavedData();
        var asset = CargoContainerSavedDataTest.loaded(1);
        for (String status : List.of("active", "invalid", "inactive")) {
            data.put(asset.withStatus(status, "test").withLoad(asset.load().withStatus("invalid", "expired")));
            var observation = data.observeActivity(1, 1000, false, true);
            assertEquals(0, observation.unloadedSince());
            assertFalse(observation.expired(1000, 100, 100));
        }
    }

    @Test
    void unloadedAndOfflineAreIndependentWholeAssetExpiryCriteria() {
        var activity = new CargoAssetActivity(0, 0).observe(1000, true, true);
        activity = activity.observe(1100, true, true);
        assertEquals(1000, activity.unloadedSince());
        assertTrue(activity.expired(1100, 100, 1000));
        assertFalse(activity.expired(1099, 100, 1000));
        var offline = new CargoAssetActivity(0, 1000).observe(1200, false, false);
        assertTrue(offline.expired(1200, 1000, 200));
    }

    @Test
    void reloadAndOnlineReturnResetTheirRespectiveClocks() {
        var activity = new CargoAssetActivity(1000, 1000).observe(2000, false, true);
        assertEquals(new CargoAssetActivity(0, 2000), activity);
        assertFalse(activity.expired(2000, 100, 100));
        assertEquals(3000, activity.observe(3000, true, false).unloadedSince());
    }

    @Test
    void disabledCriteriaUnknownHistoryAndClockRollbackCannotExpireImmediately() {
        assertFalse(new CargoAssetActivity(1000, 1000).expired(100000, 0, 0));
        assertFalse(new CargoAssetActivity(1000, 1000).expired(500, 100, 100));
        var first = new CargoAssetActivity(0, 0).observe(100000, true, false);
        assertFalse(first.expired(100000, 100, 100));
    }

    @Test
    void activitySurvivesRestartAndShortOnlineSessionsAreRecorded() {
        var data = new CargoContainerSavedData();
        var asset = CargoContainerSavedDataTest.loaded(1);
        data.put(asset);
        data.observeActivity(1, 1000, true, false);
        data.recordOwnerOnline(asset.ownerId(), 1500);
        var restored = CargoTestFixtures.roundTripEquipment(data);
        assertEquals(new CargoAssetActivity(1000, 1500), restored.observeActivity(1, 1600, true, false));
        restored.remove(1);
        restored.put(asset);
        assertEquals(new CargoAssetActivity(2000, 2000), restored.observeActivity(1, 2000, true, false));
    }

    @Test
    void maintenanceCursorVisitsActiveAndInactiveAssetsWithoutStarvation() {
        var data = new CargoContainerSavedData();
        for (int id = 1; id <= 130; id++) data.put(CargoContainerSavedDataTest.loaded(id));
        assertEquals(128, data.pollMaintenance(128).getLast().containerId());
        data.remove(129);
        assertEquals(List.of(130L), data.pollMaintenance(128).stream().map(CargoContainerInstance::containerId).toList());
        assertEquals(1, data.pollMaintenance(1).getFirst().containerId());
        assertTrue(data.pollMaintenance(0).isEmpty());
    }

    @Test
    void replacingPhysicalIdentityStartsANewUnloadedPeriodButPreservesOwnerHistory() {
        var data = new CargoContainerSavedData();
        var asset = CargoContainerSavedDataTest.loaded(1);
        data.put(asset);
        data.observeActivity(1, 1000, true, false);
        data.put(asset.withPhysical(asset.physical().withPhysics("sable", "replacement", 6)));
        assertEquals(new CargoAssetActivity(2000, 1000), data.observeActivity(1, 2000, true, false));
    }

    @Test
    void pendingDeletionRetainsBothLoadAndContainerUntilPhysicalDeletionCompletes() {
        var data = new CargoContainerSavedData();
        var asset = CargoContainerSavedDataTest.loaded(1);
        data.put(asset.withStatus("pending_removal", "physical_removal_pending"));
        data.queueRemoval(1, "minecraft:the_nether");
        var restored = CargoTestFixtures.roundTripEquipment(data);
        assertEquals(asset.load(), data.get(1).load()); // Payload remains until deletion; native save restoration has a GameTest.
        assertEquals(asset.container(), restored.get(1).container());
        assertTrue(restored.isRemovalPending(1));
        restored.remove(1);
        assertNull(restored.get(1));
        assertTrue(restored.pollPendingRemovals(64).isEmpty());
    }
}
