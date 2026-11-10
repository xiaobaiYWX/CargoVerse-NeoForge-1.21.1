package cn.or15.cargoverse.cargo;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpatialIndexTest {
    @Test
    void cargoMovesBetweenChunkBucketsAndCanBeRemoved() {
        CargoSpatialIndex.LevelIndex index = new CargoSpatialIndex.LevelIndex();
        CargoPhysicalState physical = physical();
        index.putResolved(new CargoSpatialIndex.IndexedCargo(7L, physical, null, 2, 4, 2), 20L);
        assertEquals(List.of(7L), ids(index.query(0, 0, 0, 15, 10, 15)));
        index.putResolved(new CargoSpatialIndex.IndexedCargo(7L, physical, null, 34, 4, 2), 40L);
        assertTrue(index.query(0, 0, 0, 15, 10, 15).isEmpty());
        assertEquals(List.of(7L), ids(index.query(32, 0, 0, 47, 10, 15)));
        index.remove(7L);
        assertTrue(index.query(32, 0, 0, 47, 10, 15).isEmpty());
    }

    @Test
    void movementPollingHonorsBudgetAndRoundRobinOrder() {
        CargoSpatialIndex.LevelIndex index = new CargoSpatialIndex.LevelIndex();
        for (long id = 1; id <= 5; id++)
            index.putResolved(new CargoSpatialIndex.IndexedCargo(id, physical(), null, id, 0, 0), 10L);
        assertEquals(List.of(1L, 2L), index.pollDueMovement(10L, 2));
        assertEquals(List.of(3L, 4L), index.pollDueMovement(10L, 2));
        assertEquals(List.of(5L), index.pollDueMovement(10L, 2));
    }

    @Test
    void savedPhysicalStatesAreReadInStableBoundedBatches() {
        CargoContainerSavedData data = new CargoContainerSavedData();
        for (long id = 1; id <= 5; id++) data.put(CargoContainerSavedDataTest.loaded(id));
        List<Long> first = data.physicalEntriesAfter(0L, 2, "minecraft:overworld").stream()
            .map(java.util.Map.Entry::getKey).toList();
        List<Long> second = data.physicalEntriesAfter(first.getLast(), 2, "minecraft:overworld").stream()
            .map(java.util.Map.Entry::getKey).toList();
        assertEquals(List.of(1L, 2L), first);
        assertEquals(List.of(3L, 4L), second);
    }

    private static List<Long> ids(List<CargoSpatialIndex.IndexedCargo> cargo) {
        return cargo.stream().map(CargoSpatialIndex.IndexedCargo::containerId).sorted().toList();
    }

    private static CargoPhysicalState physical() {
        return new CargoPhysicalState("minecraft:overworld", "", "", 0, "template",
            BlockPos.ZERO, 1, 1, 1, 1);
    }
}
