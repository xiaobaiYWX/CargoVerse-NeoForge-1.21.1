package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoContainerManufacturingPriceArchitectureTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot();

    @Test
    void containerAndManufacturerDefinitionsDoNotOwnManufacturingPrice() throws Exception {
        Path containers = ROOT.resolve(
            "src/main/resources/data/cargoverse/cargo_containers");
        try (var files = Files.walk(containers)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                assertFalse(JsonParser.parseString(Files.readString(file))
                    .getAsJsonObject().has("base_value"), file.toString());
            }
        }

        String container = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/cargo/data/CargoContainerDefinition.java"));
        String manufacturer = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/cargo/data/ManufacturerDefinition.java"));
        assertFalse(container.contains("int baseValue"));
        assertFalse(manufacturer.contains("double valueMultiplier"));
    }

    @Test
    void purchasePricingComesFromTheSelectedManufacturingRecipe() throws Exception {
        String purchase = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/trade/CargoManufacturingTransaction.java"));
        assertTrue(purchase.contains("manufacturing.currencyId()"));
        assertTrue(purchase.contains("manufacturing.price()"));
        assertFalse(purchase.contains("offer.stats().baseValue()"));

        Path definition = ROOT.resolve("src/main/resources/data/cargoverse/trade_points/"
            + "trade_points_subfunctions/cargo_manufacturing_platform_definitions/"
            + "market/test_station/all_containers.json");
        var recipes = JsonParser.parseString(Files.readString(definition))
            .getAsJsonObject().getAsJsonArray("recipes");
        assertTrue(recipes.size() > 0);
        recipes.forEach(recipe -> assertTrue(recipe.getAsJsonObject()
            .getAsJsonObject("currency_cost").has("amount")));
    }

    @Test
    void manufacturingFlowKeepsFacadeProjectionAndTransactionSeparated()
        throws Exception {
        String facade = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/trade/CargoManufacturingPurchaseService.java"));
        String transaction = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/trade/CargoManufacturingTransaction.java"));
        String blockEntity = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/"
                + "CargoManufacturingPlatformBlockEntity.java"));

        assertTrue(facade.contains("CargoManufacturingTransaction.execute"));
        assertFalse(facade.contains("CurrencyService"));
        assertFalse(facade.contains("TradePointInventoryService"));
        assertTrue(transaction.contains("CargoManufacturingItemMatcher.assess"));
        assertTrue(transaction.contains("CargoManufacturingItemMatcher.consume"));
        assertFalse(transaction.contains("TradePointInventoryService"));
        assertTrue(transaction.contains("addCompensation"));
        assertTrue(blockEntity.contains("CargoManufacturingDisplayService.project"));
        assertFalse(blockEntity.contains("CargoDataReloadListener"));
        assertFalse(blockEntity.contains("TradePointDayProcessor"));
    }
}
