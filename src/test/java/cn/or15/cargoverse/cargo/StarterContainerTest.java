package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StarterContainerTest {
    @Test void markerSurvivesUpdatesAndPersistenceWithNormalDispatchCost() {
        var source = CargoContainerSavedDataTest.loaded(42L);
        var starter = new CargoContainerInstance(source.containerId(), source.ownerId(), source.instanceId(),
            source.containerDefinitionId(), source.container(), source.durability(), source.load(),
            source.physical(), source.status(), source.invalidReason(), source.createdGameTime(),
            source.statusSinceEpochMillis(), source.sourceTerminal(), true);
        var updated = starter.withLoad(CargoLoad.EMPTY).withContainer(source.container())
            .withPhysical(source.physical()).withStatus("invalid", "destroyed");
        var restored = CargoContainerInstanceCodec.decode(CargoContainerInstanceCodec.encode(updated));
        assertNotNull(restored);
        assertTrue(restored.starterContainer());
        int points = CargoContainerDispatchPoints.pointsFor(source);
        assertTrue(points > 0);
        assertEquals(points, CargoContainerDispatchPoints.pointsFor(restored));
        assertEquals(points, CargoDisplaySnapshot.fromAsset(restored).dispatchPoints());
        var usage = CargoContainerDispatchPoints.usage(java.util.List.of(starter), "S");
        assertEquals(points, usage.occupied());
    }

    @Test void existingOrdinarySavesDoNotBecomeStarterEquipment() {
        var tag = CargoContainerInstanceCodec.encode(CargoContainerSavedDataTest.loaded(7L));
        tag.remove("StarterContainer");
        assertFalse(CargoContainerInstanceCodec.decode(tag).starterContainer());
    }
}
