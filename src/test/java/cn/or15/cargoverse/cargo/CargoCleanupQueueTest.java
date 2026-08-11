package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoCleanupQueueTest {
    @Test
    void statusCandidatesRotateWithinTheRequestedBudget() {
        CargoRuntimeSavedData data = new CargoRuntimeSavedData();
        data.putEntry(runtimeEntry(1L, "invalid"));
        data.putEntry(runtimeEntry(2L, "sold"));
        data.putEntry(runtimeEntry(3L, "invalid"));

        assertEquals(List.of(1L, 2L), data.cleanupCandidates(2).stream()
            .map(CargoRuntimeSavedData.Entry::shipId).toList());
        assertEquals(List.of(3L, 1L), data.cleanupCandidates(2).stream()
            .map(CargoRuntimeSavedData.Entry::shipId).toList());
    }

    @Test
    void runtimeOrphanChecksDoNotExceedTheirBudget() {
        CargoRuntimeSavedData data = new CargoRuntimeSavedData();
        data.putEntry(runtimeEntry(1L, "active"));
        data.putEntry(runtimeEntry(2L, "active"));
        data.putEntry(runtimeEntry(3L, "active"));

        assertEquals(0, data.cleanupOrphans(id -> false, 10L, 1L, 1));
        assertEquals(0, data.cleanupOrphans(id -> false, 12L, 1L, 1));
        assertEquals(0, data.cleanupOrphans(id -> false, 12L, 1L, 1));
        assertEquals(1, data.cleanupOrphans(id -> false, 12L, 1L, 1));
        assertTrue(data.findByShipId(1L) == null);
        assertTrue(data.findByShipId(2L) != null);
        assertTrue(data.findByShipId(3L) != null);
    }

    @Test
    void physicalCleanupAndPendingRemovalAreBudgetedAndDimensionAware() {
        CargoBoxSavedData data = new CargoBoxSavedData();
        data.put(1L, physicalEntry());
        data.put(2L, physicalEntry());
        data.put(3L, physicalEntry());
        data.queueRemoval(3L, "minecraft:the_nether");

        List<CargoBoxSavedData.PendingRemoval> pending = data.pollPendingRemovals(1);
        assertEquals(1, pending.size());
        assertEquals("minecraft:the_nether", pending.getFirst().dimensionId());
        CompoundTag saved = data.save(new CompoundTag(), null);
        assertEquals("minecraft:the_nether",
            saved.getList("PendingRemovalEntries", Tag.TAG_COMPOUND).getCompound(0).getString("Dimension"));

        assertTrue(data.cleanupOrphans(id -> false, 10L, 1L, 1).isEmpty());
        assertTrue(data.cleanupOrphans(id -> false, 12L, 1L, 1).isEmpty());
        assertTrue(data.cleanupOrphans(id -> false, 12L, 1L, 1).isEmpty());
        assertEquals(List.of(1L), data.cleanupOrphans(id -> false, 12L, 1L, 1));
        assertTrue(data.get(1L) == null);
        assertTrue(data.get(2L) != null);
        assertTrue(data.get(3L) != null);
    }

    private static CargoRuntimeSavedData.Entry runtimeEntry(long shipId, String status) {
        return new CargoRuntimeSavedData.Entry(
            UUID.nameUUIDFromBytes(("owner-" + shipId).getBytes()), shipId,
            "runtime-" + shipId, "ore", shipId, status, "", 1L, 1L,
            new CompoundTag(), 100.0D, 100.0D, CargoInstanceSnapshot.EMPTY, 0, 0, 0);
    }

    private static CargoBoxSavedData.CargoBoxEntry physicalEntry() {
        return new CargoBoxSavedData.CargoBoxEntry(
            "runtime", "owner", "preset", "name", "ore", "basic", "", "active", "",
            "sable", "physics", 1, "template", BlockPos.ZERO, 1, 1, 1, 1, 1L, "", 0);
    }
}
