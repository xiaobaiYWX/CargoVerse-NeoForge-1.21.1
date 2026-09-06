package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoContainerDispatchPointsTest {
    @Test
    void onlyActiveAssetsConsumePointsAndPendingDeletionReleasesThem() {
        UUID owner = UUID.randomUUID();
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(withOwnerAndStatus(1L, owner, "active"));
        data.put(withOwnerAndStatus(2L, owner, "active"));
        data.put(withOwnerAndStatus(3L, owner, "invalid"));

        var full = CargoContainerDispatchPoints.usage(data.ownedBy(owner), "S");
        assertEquals(4, full.occupied());
        assertEquals(4, full.budget());
        assertFalse(full.canAcquire(1));

        data.put(withOwnerAndStatus(1L, owner, "pending_removal"));
        var released = CargoContainerDispatchPoints.usage(data.ownedBy(owner), "S");
        assertEquals(2, released.occupied());
        assertTrue(released.canAcquire(1));
        assertEquals(3, data.ownedBy(owner).size(), "Pending/invalid assets remain persisted until removal");
    }

    @Test
    void overBudgetOwnershipIsPreservedButCannotGrow() {
        UUID owner = UUID.randomUUID();
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(withOwnerAndStatus(1L, owner, "active"));
        data.put(withOwnerAndStatus(2L, owner, "active"));
        data.put(withOwnerAndStatus(3L, owner, "active"));

        var usage = CargoContainerDispatchPoints.usage(data.ownedBy(owner), "S");
        assertEquals(6, usage.occupied());
        assertEquals(3, data.ownedBy(owner).size());
        assertFalse(usage.canAcquire(1));
    }

    private static CargoContainerInstance withOwnerAndStatus(long id, UUID owner, String status) {
        CargoContainerInstance source = CargoContainerSavedDataTest.loaded(id);
        CargoContainerSnapshot equipment = new CargoContainerSnapshot(
            source.container().displayName(), source.container().description(), source.container().templateId(),
            source.container().manufacturerId(), source.container().sizeClass(), 2,
            source.container().capacity(), source.container().emptyMass(), source.container().maxDurability(),
            source.container().allowedCargoClasses(),
            source.container().cargoCapacityProfiles(),
            source.container().purchaseCurrencyId(), source.container().purchasePrice());
        return new CargoContainerInstance(id, owner, source.instanceId(), "test:missing_definition",
            equipment, source.durability(), CargoLoad.EMPTY, source.physical(), status, "", 1L, 0L,
            source.sourceTerminal());
    }
}
