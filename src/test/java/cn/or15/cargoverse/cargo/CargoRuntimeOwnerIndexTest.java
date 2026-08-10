package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoRuntimeOwnerIndexTest {
    @Test
    void ownerIndexTracksLoadUpdateAndRemoval() {
        UUID firstOwner = UUID.randomUUID();
        UUID secondOwner = UUID.randomUUID();
        CargoRuntimeSavedData data = new CargoRuntimeSavedData();
        data.putEntry(entry(firstOwner, 1L, 101L, "ore"));
        data.putEntry(entry(firstOwner, 2L, 102L, "food"));
        data.putEntry(entry(secondOwner, 3L, 201L, "ore"));

        assertEquals(2, data.entriesOwnedBy(firstOwner).size());
        assertEquals(1, data.entriesOwnedBy(secondOwner).size());
        assertEquals(1, data.countActiveByCargoDefinition(firstOwner, "ore"));

        data.putEntry(entry(firstOwner, 1L, 103L, "ore"));
        assertEquals(java.util.List.of(102L, 103L), data.entriesOwnedBy(firstOwner).stream()
            .map(CargoRuntimeSavedData.Entry::shipId).sorted().toList());
        assertTrue(data.findByShipId(101L) == null);

        CompoundTag saved = data.save(new CompoundTag(), null);
        CargoRuntimeSavedData loaded = CargoRuntimeSavedData.load(saved);
        assertEquals(2, loaded.entriesOwnedBy(firstOwner).size());

        loaded.clearByShipId(firstOwner, 102L);
        loaded.clearByShipId(firstOwner, 103L);
        assertTrue(loaded.entriesOwnedBy(firstOwner).isEmpty());
        assertEquals(1, loaded.entriesOwnedBy(secondOwner).size());
    }

    private static CargoRuntimeSavedData.Entry entry(UUID ownerId, long entryId, long shipId, String definitionId) {
        return new CargoRuntimeSavedData.Entry(
            ownerId, entryId, "runtime-" + entryId, definitionId, shipId,
            "active", "", 1L, 1L, new CompoundTag(), 100.0D, 100.0D,
            CargoInstanceSnapshot.EMPTY, 0, 0, 0
        );
    }
}
