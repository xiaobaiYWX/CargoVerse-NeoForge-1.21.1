package cn.or15.cargoverse.cargo;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StarterContainerTest {
    @Test void markerSurvivesUpdatesAndPersistenceWithZeroEffectiveDispatchCost() {
        var source = CargoContainerSavedDataTest.loaded(42L);
        var starter = new CargoContainerInstance(source.containerId(), source.ownerId(), source.instanceId(),
            source.containerDefinitionId(), source.container(), source.load(),
            source.physical(), source.status(), source.invalidReason(), source.createdGameTime(),
            source.statusSinceEpochMillis(), source.sourceTerminal(), true);
        var updated = starter.withLoad(CargoLoad.EMPTY).withContainer(source.container())
            .withPhysical(source.physical()).withStatus("invalid", "destroyed");
        var restored = CargoContainerInstanceCodec.decode(CargoContainerInstanceCodec.encode(updated),null);
        assertNotNull(restored);
        assertTrue(restored.starterContainer());
        int points = CargoContainerDispatchPoints.pointsFor(source);
        assertTrue(points > 0);
        assertEquals(source.container().dispatchPoints(), restored.container().dispatchPoints(),
            "The stored model cost is preserved; the asset entitlement supplies the exemption");
        assertEquals(0, CargoContainerDispatchPoints.pointsFor(restored));
        assertEquals(0, CargoDisplaySnapshot.fromAsset(restored).dispatchPoints());
        var usage = CargoContainerDispatchPoints.usage(java.util.List.of(starter), "S");
        assertEquals(0, usage.occupied());
        assertEquals(points, CargoContainerDispatchPoints.usage(java.util.List.of(source, starter), "S").occupied(),
            "An ordinary copy of the same model must still consume points");
    }

    @Test void existingOrdinarySavesDoNotBecomeStarterEquipment() {
        var tag = CargoContainerInstanceCodec.encode(CargoContainerSavedDataTest.loaded(7L));
        tag.remove("StarterContainer");
        tag.remove("Load");
        assertFalse(CargoContainerInstanceCodec.decode(tag,null).starterContainer());
    }
}
