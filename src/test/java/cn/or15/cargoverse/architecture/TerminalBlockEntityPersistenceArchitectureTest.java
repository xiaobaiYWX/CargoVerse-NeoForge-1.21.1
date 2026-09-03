package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalBlockEntityPersistenceArchitectureTest {
    @Test
    void terminalBlockEntitiesKeepTheirOwnedPersistenceBoundaries() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String platform = Files.readString(root.resolve("CargoManufacturingPlatformBlockEntity.java"));

        assertTrue(platform.contains("tag.putString(\"TradePointId\""));
        assertTrue(platform.contains("tag.getString(\"TradePointId\""));
    }

    @Test
    void cargoManufacturingPlatformOwnsConfigurationAndUsesManufacturingServices() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String platform = Files.readString(root.resolve("CargoManufacturingPlatformBlockEntity.java"));

        assertTrue(platform.lines().count() <= 300,
            "CargoManufacturingPlatformBlockEntity grew beyond its orchestration boundary");
        assertTrue(platform.contains("CargoManufacturingOfferService.catalog("));
        assertTrue(platform.contains("CargoManufacturingDisplayService.project("));
        assertFalse(platform.contains("TradePointInventoryService"));
    }

}
