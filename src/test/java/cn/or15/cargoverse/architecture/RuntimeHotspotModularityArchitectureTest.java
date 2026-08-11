package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeHotspotModularityArchitectureTest {
    @Test
    void shipSensorDelegatesScanning() throws Exception {
        Path root = blockEntityRoot();
        String sensor = Files.readString(root.resolve("AbstractShipSensorBlockEntity.java"));
        assertTrue(sensor.lines().count() <= 300, "Ship sensor block entity became a monolith again");
        assertTrue(sensor.contains("ShipSensorScanService.scan("));
        assertFalse(sensor.contains("queryPhysicalBounds("));
        for (String module : List.of("ShipSensorScanService.java", "ShipSensorScanResult.java",
            "ShipSensorPersistence.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing ship sensor module: " + module);
        }
    }

    @Test
    void freightMagnetDelegatesGroupAndGeometryLogic() throws Exception {
        Path root = blockEntityRoot();
        String magnet = Files.readString(root.resolve("FreightMagnetBlockEntity.java"));
        assertTrue(magnet.lines().count() <= 280, "Freight magnet block entity became a monolith again");
        assertTrue(magnet.contains("FreightMagnetGroupController.synchronize(this)"));
        assertTrue(magnet.contains("FreightMagnetGeometry.guideTogether("));
        assertFalse(magnet.contains("ArrayDeque<BlockPos>"));
        for (String module : List.of("FreightMagnetGroupController.java", "FreightMagnetGeometry.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing freight magnet module: " + module);
        }
    }

    @Test
    void cargoRuntimeSavedDataDelegatesIndexesAndCodec() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/cargo");
        String data = Files.readString(root.resolve("CargoRuntimeSavedData.java"));
        assertTrue(data.lines().count() <= 280, "Cargo runtime SavedData became a monolith again");
        assertTrue(data.contains("new CargoRuntimeIndex()"));
        assertTrue(data.contains("CargoRuntimeEntryCodec.decode("));
        assertTrue(data.contains("CargoRuntimeEntryCodec.encode("));
        assertFalse(data.contains("entriesByShipId"));
        for (String module : List.of("CargoRuntimeIndex.java", "CargoRuntimeEntryCodec.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing cargo runtime module: " + module);
        }
    }

    private static Path blockEntityRoot() {
        return CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
    }
}
