package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoManufacturingPlatformDisplaySnapshotTest {
    @Test
    void compatibleCargoClassesSurviveClientSnapshotRoundTrip() {
        var snapshot = new CargoManufacturingPlatformDisplaySnapshot(
            1, 3, "Atlas", "Description",
            List.of("raw_resource", "agriculture", "raw_resource"),
            10, 100.0D, 22.5D, 1, 80, "终币", 0, 1,
            List.of(), List.of(), CargoStructurePreviewSnapshot.EMPTY);

        var decoded = CargoManufacturingPlatformDisplaySnapshot.read(snapshot.write());

        assertEquals(List.of("agriculture", "raw_resource"),
            decoded.compatibleCargoClasses());
        assertEquals(10, decoded.capacity());
    }
}
