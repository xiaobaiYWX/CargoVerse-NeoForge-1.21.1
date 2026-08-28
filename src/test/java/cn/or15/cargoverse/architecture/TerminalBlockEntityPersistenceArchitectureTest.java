package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalBlockEntityPersistenceArchitectureTest {
    @Test
    void terminalBlockEntitiesDelegateNbtModels() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String spawner = Files.readString(root.resolve("CargoSpawnerBlockEntity.java"));
        String shop = Files.readString(root.resolve("ShopTerminalBlockEntity.java"));

        assertTrue(spawner.contains("CargoSpawnerPersistence.save("));
        assertTrue(spawner.contains("CargoSpawnerPersistence.load("));
        assertFalse(spawner.contains("tag.putString(\"TradePointId\""));
        assertTrue(shop.contains("ShopTerminalPersistence.save("));
        assertTrue(shop.contains("ShopTerminalPersistence.load("));
        assertFalse(shop.contains("new ListTag()"));
        assertTrue(Files.isRegularFile(root.resolve("CargoSpawnerPersistence.java")));
        assertTrue(Files.isRegularFile(root.resolve("ShopTerminalPersistence.java")));
    }

    @Test
    void cargoMachineryTableDelegatesConfigurationAndUsesContainerOffers() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String spawner = Files.readString(root.resolve("CargoSpawnerBlockEntity.java"));

        assertTrue(spawner.lines().count() <= 400, "CargoSpawnerBlockEntity grew beyond its orchestration boundary");
        assertTrue(spawner.contains("new CargoSpawnerConfig()"));
        assertTrue(spawner.contains("CargoContainerOfferService.containerIds()"));
        assertFalse(spawner.contains("new CargoSpawnerSaleRound()"));
        assertFalse(spawner.contains("new CargoSpawnerStockService()"));
        assertFalse(spawner.contains("SALE_SLOT_SEPARATOR"));
        assertFalse(spawner.contains("visibleCargoDefinitionIds"));
        assertFalse(spawner.contains("TradePointInventoryService"));

        for (String module : new String[] {
            "CargoSpawnerConfig.java",
            "CargoSpawnerPersistence.java"
        }) {
            assertTrue(Files.isRegularFile(root.resolve(module)), module + " is missing");
        }
    }

    @Test
    void shopTerminalDelegatesCatalogOutputPricingAndPersistence() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String shop = Files.readString(root.resolve("ShopTerminalBlockEntity.java"));

        assertTrue(shop.lines().count() <= 300, "ShopTerminalBlockEntity grew beyond its orchestration boundary");
        assertTrue(shop.contains("new ShopTerminalCatalog()"));
        assertTrue(shop.contains("new ShopTerminalOutputInventory()"));
        assertTrue(shop.contains("new ShopTerminalPricing()"));
        assertFalse(shop.contains("visibleCommodityIds = new ArrayList"));
        assertFalse(shop.contains("pendingOutput = new ArrayList"));
        assertFalse(shop.contains("TradePointInventoryService"));
        assertFalse(shop.contains("TradePointPricingService"));

        for (String module : new String[] {
            "ShopTerminalCatalog.java",
            "ShopTerminalOutputInventory.java",
            "ShopTerminalPricing.java",
            "ShopTerminalPersistence.java"
        }) {
            assertTrue(Files.isRegularFile(root.resolve(module)), module + " is missing");
        }
    }
}
