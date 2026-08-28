package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoContainerOwnerIndexTest {
    @Test
    void ownerIndexTracksUpdateRoundTripAndRemoval() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(empty(1L, first, "cargoverse:raw_resource/ore"));
        data.put(empty(2L, first, "food"));
        data.put(empty(3L, second, "cargoverse:raw_resource/ore"));

        assertEquals(2, data.ownedBy(first).size());
        assertEquals(1, data.countActive(first, "cargoverse:raw_resource/ore"));

        data.put(empty(1L, second, "cargoverse:raw_resource/ore"));
        assertEquals(java.util.List.of(2L), data.ownedBy(first).stream()
            .map(CargoContainerInstance::containerId).toList());

        CargoContainerSavedData restored = CargoContainerSavedData.load(data.save(new CompoundTag(), null), null);
        restored.remove(2L);
        assertTrue(restored.ownedBy(first).isEmpty());
        assertEquals(2, restored.ownedBy(second).size());
    }

    private static CargoContainerInstance empty(long id, UUID owner, String definitionId) {
        CargoContainerInstance sample = CargoContainerSavedDataTest.loaded(id);
        return new CargoContainerInstance(id, owner, sample.instanceId(), definitionId, sample.container(),
            sample.durability(), CargoLoad.EMPTY, sample.physical(), "active", "", 1L, 0L, sample.sourceTerminal());
    }
}
