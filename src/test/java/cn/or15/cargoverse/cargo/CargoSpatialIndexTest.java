package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpatialIndexTest {
    @Test
    void cargoMovesOnlyBetweenItsPreviousAndNextChunkBuckets() {
        CargoSpatialIndex.LevelIndex index = new CargoSpatialIndex.LevelIndex();
        CargoBoxSavedData.CargoBoxEntry metadata = entry();

        index.putResolved(new CargoSpatialIndex.IndexedCargo(7L, metadata, null, 2.0D, 4.0D, 2.0D), 20L);
        assertEquals(List.of(7L), ids(index.query(0, 0, 0, 15, 10, 15)));

        index.putResolved(new CargoSpatialIndex.IndexedCargo(7L, metadata, null, 34.0D, 4.0D, 2.0D), 40L);
        assertTrue(index.query(0, 0, 0, 15, 10, 15).isEmpty());
        assertEquals(List.of(7L), ids(index.query(32, 0, 0, 47, 10, 15)));

        index.remove(7L);
        assertTrue(index.query(32, 0, 0, 47, 10, 15).isEmpty());
    }

    @Test
    void movementPollingHonorsItsBudgetAndRoundRobinOrder() {
        CargoSpatialIndex.LevelIndex index = new CargoSpatialIndex.LevelIndex();
        CargoBoxSavedData.CargoBoxEntry metadata = entry();
        for (long id = 1L; id <= 5L; id++) {
            index.putResolved(new CargoSpatialIndex.IndexedCargo(id, metadata, null, id, 0, 0), 10L);
        }

        assertEquals(List.of(1L, 2L), index.pollDueMovement(10L, 2));
        assertEquals(List.of(3L, 4L), index.pollDueMovement(10L, 2));
        assertEquals(List.of(5L), index.pollDueMovement(10L, 2));
        assertTrue(index.pollDueMovement(10L, 2).isEmpty());
    }

    @Test
    void removingAndReaddingMovementEntryPreservesUniqueRoundRobinMembership() {
        CargoSpatialIndex.LevelIndex index = new CargoSpatialIndex.LevelIndex();
        CargoBoxSavedData.CargoBoxEntry metadata = entry();
        for (long id = 1L; id <= 3L; id++) {
            index.putResolved(new CargoSpatialIndex.IndexedCargo(id, metadata, null, id, 0, 0), 10L);
        }

        index.remove(2L);
        index.putResolved(new CargoSpatialIndex.IndexedCargo(2L, metadata, null, 2, 0, 0), 10L);

        assertEquals(List.of(1L, 3L, 2L), index.pollDueMovement(10L, 3));
        assertTrue(index.pollDueMovement(10L, 3).isEmpty());
    }

    @Test
    void savedMetadataCanBeReadInStableBoundedBatches() {
        CargoBoxSavedData metadata = new CargoBoxSavedData();
        for (long id = 1L; id <= 5L; id++) metadata.put(id, entry());

        List<Long> first = metadata.entriesAfter(0L, 2).stream().map(java.util.Map.Entry::getKey).toList();
        List<Long> second = metadata.entriesAfter(first.getLast(), 2).stream().map(java.util.Map.Entry::getKey).toList();
        List<Long> third = metadata.entriesAfter(second.getLast(), 2).stream().map(java.util.Map.Entry::getKey).toList();

        assertEquals(List.of(1L, 2L), first);
        assertEquals(List.of(3L, 4L), second);
        assertEquals(List.of(5L), third);
    }

    private static List<Long> ids(List<CargoSpatialIndex.IndexedCargo> cargo) {
        return cargo.stream().map(CargoSpatialIndex.IndexedCargo::cargoBoxId).sorted().toList();
    }

    private static CargoBoxSavedData.CargoBoxEntry entry() {
        return new CargoBoxSavedData.CargoBoxEntry(
            "runtime", "owner", "preset", "cargo", "none", "S", "", "active", "",
            "", "", 0, "template", BlockPos.ZERO, 1, 1, 1, 1, 0L, "", 0
        );
    }
}
