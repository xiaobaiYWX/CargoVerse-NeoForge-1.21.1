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

    @Test
    void starterDoesNotIncreaseFullOrOverBudgetOwnership() {
        UUID owner = UUID.randomUUID();
        var ordinary = withOwnerAndStatus(1L, owner, "active");
        var starter = new CargoContainerInstance(4L, owner, "starter",
            ordinary.containerDefinitionId(), ordinary.container(),
            ordinary.load(), ordinary.physical(), "active", "", 1L, 0L,
            ordinary.sourceTerminal(), true);
        var full = CargoContainerDispatchPoints.usage(java.util.List.of(
            ordinary, withOwnerAndStatus(2L, owner, "active"), starter), "S");
        assertEquals(4, full.occupied());
        assertEquals(0, CargoContainerDispatchPoints.pointsFor(starter));
        assertFalse(full.canAcquire(1));
        var over = CargoContainerDispatchPoints.usage(java.util.List.of(
            ordinary, withOwnerAndStatus(2L, owner, "active"),
            withOwnerAndStatus(3L, owner, "active"), starter), "S");
        assertEquals(6, over.occupied());
        assertFalse(over.canAcquire(1), "Starter exemption does not permit extra ordinary purchases");
    }

    private static CargoContainerInstance withOwnerAndStatus(long id, UUID owner, String status) {
        CargoContainerInstance source = CargoContainerSavedDataTest.loaded(id);
        CargoContainerSnapshot equipment = new CargoContainerSnapshot(
            source.container().displayName(), source.container().description(), source.container().templateId(),
            source.container().manufacturerId(), source.container().sizeClass(), 2,
            source.container().capacity(), source.container().emptyMass(),
            source.container().allowedCargoClasses(),
            source.container().cargoClassCapacityProfiles(),
            source.container().purchaseCurrencyId(), source.container().purchasePrice());
        return new CargoContainerInstance(id, owner, source.instanceId(), "test:missing_definition",
            equipment, CargoLoad.EMPTY, source.physical(), status, "", 1L, 0L,
            source.sourceTerminal());
    }
    @Test void constructionReservesPointsBeforeAContainerExistsPhysically() {
        var owner=UUID.randomUUID();var building=withOwnerAndStatus(5L,owner,"building");
        var usage=CargoContainerDispatchPoints.usage(java.util.List.of(building),"S");
        assertEquals(2,usage.occupied());assertFalse(building.isActive());
        assertEquals(0,CargoContainerDispatchPoints.usage(java.util.List.of(),"S").occupied());
    }

}
