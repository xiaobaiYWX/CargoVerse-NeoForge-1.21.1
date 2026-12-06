package cn.or15.cargoverse.cargo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoCleanupQueueTest {
    @Test
    void pendingPhysicalRemovalIsBoundedDimensionAwareAndPersisted() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(CargoContainerSavedDataTest.loaded(1L));
        data.put(CargoContainerSavedDataTest.loaded(2L));
        data.queueRemoval(1L, "minecraft:the_nether");
        data.queueRemoval(2L, "minecraft:overworld");

        List<CargoContainerSavedData.CargoPhysicalRemoval> pending = data.pollPendingRemovals(1);
        assertEquals(1, pending.size());
        assertEquals("minecraft:the_nether", pending.getFirst().dimensionId());
        CompoundTag saved = data.save(new CompoundTag(), null);
        assertEquals(2, saved.getList("PendingPhysicalRemovals", Tag.TAG_COMPOUND).size());
    }

    @Test
    void removingAssetAlsoAcknowledgesItsPendingPhysicalRemoval() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        data.put(CargoContainerSavedDataTest.loaded(9L));
        data.queueRemoval(9L, "minecraft:overworld");
        data.remove(9L);

        assertEquals(List.of(), data.pollPendingRemovals(1));
    }
}
