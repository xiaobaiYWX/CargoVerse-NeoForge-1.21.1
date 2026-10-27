package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoManufacturingPlatformDisplaySnapshotTest {
    @Test void allSevenNumericalCapabilitiesSurviveTheManufacturingSnapshot() {
        var labels=cn.or15.cargoverse.cargo.transport.model.TransportLabels.capabilities(
            new cn.or15.cargoverse.cargo.transport.model.TransportCapabilities(2,2,3,3,3,3,3),false);
        var snapshot=new CargoManufacturingPlatformDisplaySnapshot(0,1,"Box","",List.of("solid"),50,20,1,0,"VB",
            0,1,List.of(),labels,CargoStructurePreviewSnapshot.EMPTY);
        assertEquals(labels,CargoManufacturingPlatformDisplaySnapshot.read(snapshot.write()).protectionLevels());
        org.junit.jupiter.api.Assertions.assertFalse(snapshot.write().contains("SpecialDesigns"));
    }
    @Test
    void compatibleCargoClassesSurviveClientSnapshotRoundTrip() {
        var snapshot = new CargoManufacturingPlatformDisplaySnapshot(
            1, 3, "Atlas", "Description",
            List.of("raw_resource", "agriculture", "raw_resource"),
            10, 22.5D, 1, 80, "终币", 0, 1,
            List.of(), List.of(), CargoStructurePreviewSnapshot.EMPTY);

        var decoded = CargoManufacturingPlatformDisplaySnapshot.read(snapshot.write());

        assertEquals(List.of("agriculture", "raw_resource"),
            decoded.compatibleCargoClasses());
        assertEquals(10, decoded.capacity());
    }
}
