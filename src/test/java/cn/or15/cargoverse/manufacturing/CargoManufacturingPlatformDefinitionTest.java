package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoManufacturingPlatformDefinitionTest {
    private static final ResourceLocation DEFINITION_ID = id("test:basic");
    private static final ResourceLocation CONTAINER_ID = id("test:maker/basic");
    private static final ResourceLocation CURRENCY_ID = id("cargoverse:void_byte");

    @Test
    void parsesCompleteDefinitionAndResolvesReferences() {
        CargoManufacturingPlatformDefinition definition =
            CargoManufacturingPlatformDefinition.fromJson(DEFINITION_ID,
                definitionJson(), cargoData());

        assertEquals(DEFINITION_ID, definition.id());
        assertEquals(1, definition.schemaVersion());
        assertEquals("基础货柜制造台",
            definition.displayName().toJson().getAsString());
        assertEquals(1, definition.recipes().size());
        var recipe = definition.recipes().getFirst();
        assertEquals("cargo_box_s_basic", recipe.id());
        assertEquals(1, recipe.minProsperityLevel());
        assertEquals("S", recipe.requiredLicenseLevel());
        assertEquals(CONTAINER_ID, recipe.cargoContainerDefinition());
        assertEquals(CURRENCY_ID, recipe.currencyCost().currency());
        assertEquals(80.5D, recipe.currencyCost().amount());
        assertEquals(2, recipe.stockCosts().size());
    }

    @Test
    void rejectsIncompleteInvalidAndDanglingDefinitions() {
        CargoDataSet cargo = cargoData();

        assertInvalid(json -> json.addProperty("schema_version", 2), cargo,
            "schema_version");
        assertInvalid(json -> json.addProperty("unknown", true), cargo,
            "Unknown fields");
        assertInvalid(json -> recipe(json).addProperty(
            "required_license_level", "A"), cargo, "license level");
        assertInvalid(json -> recipe(json).addProperty(
            "cargo_container_definition", "test:maker/missing"), cargo,
            "Unknown cargo container");
        assertInvalid(json -> recipe(json).getAsJsonObject("currency_cost")
            .addProperty("currency", "test:missing"), cargo,
            "Unsupported currency");
        assertInvalid(json -> recipe(json).getAsJsonArray("stock_costs")
            .get(0).getAsJsonObject().add("tags", JsonParser.parseString("[]")),
            cargo, "at least one");
        assertInvalid(json -> recipe(json).getAsJsonArray("stock_costs")
            .get(0).getAsJsonObject().addProperty("match_mode", "exact"),
            cargo, "Unknown match_mode");

        JsonObject duplicate = definitionJson();
        duplicate.getAsJsonArray("recipes").add(recipe(duplicate).deepCopy());
        assertTrue(assertThrows(IllegalArgumentException.class, () ->
            CargoManufacturingPlatformDefinition.fromJson(DEFINITION_ID,
                duplicate, cargo)).getMessage().contains("Duplicate recipe"));
    }

    @Test
    void matchesOnlyExistingInputRowsInStableLowValueOrder() {
        CargoDataSet cargo = cargoData();
        var anyOre = new CargoManufacturingPlatformDefinition.StockCost(
            CargoManufacturingPlatformDefinition.MatchMode.ANY,
            Set.of("ore"), 10.0D);
        Map<ResourceLocation, Double> inputStock = new LinkedHashMap<>();
        inputStock.put(id("test:raw_resource/high_tech"), 50.0D);
        inputStock.put(id("test:raw_resource/expensive"), 20.0D);
        inputStock.put(id("test:raw_resource/cheap_low"), 4.0D);
        inputStock.put(id("test:raw_resource/high_stock"), 12.0D);
        inputStock.put(id("test:raw_resource/no_stock"), 0.0D);
        inputStock.put(id("test:raw_resource/missing"), 999.0D);

        List<ResourceLocation> ordered =
            CargoManufacturingMaterialMatcher.orderedMatches(anyOre, cargo,
                inputStock).stream().map(good -> good.id()).toList();

        assertEquals(List.of(
            id("test:raw_resource/high_stock"),
            id("test:raw_resource/cheap_low"),
            id("test:raw_resource/expensive"),
            id("test:raw_resource/high_tech")), ordered);
    }

    @Test
    void recipeVisibilityRequiresRealMatchingInputTypesWithoutInventingTagRows() {
        CargoDataSet cargo = cargoData();
        var recipe = CargoManufacturingPlatformDefinition.fromJson(
            DEFINITION_ID, definitionJson(), cargo).recipes().getFirst();

        Map<ResourceLocation, Double> unrelated = Map.of(
            id("test:raw_resource/high_stock"), 12.0D);
        assertFalse(CargoManufacturingMaterialMatcher.hasRequiredStockTypes(
            recipe, cargo, unrelated));

        Map<ResourceLocation, Double> matchingTypes = new LinkedHashMap<>();
        matchingTypes.put(id("test:raw_resource/stone"), 0.0D);
        matchingTypes.put(id("test:raw_resource/cheap_low"), 0.0D);
        assertTrue(CargoManufacturingMaterialMatcher.hasRequiredStockTypes(
            recipe, cargo, matchingTypes));
        assertEquals(id("test:raw_resource/cheap_low"),
            CargoManufacturingMaterialMatcher.orderedTypeMatches(
                recipe.stockCosts().get(1), cargo, matchingTypes)
                .getFirst().id());
        assertTrue(CargoManufacturingMaterialMatcher.orderedMatches(
            recipe.stockCosts().get(1), cargo, matchingTypes).isEmpty());
    }

    @Test
    void allModeRequiresEveryRequestedTagOnOneExistingGood() {
        CargoDataSet cargo = cargoData();
        var allOreMetal = new CargoManufacturingPlatformDefinition.StockCost(
            CargoManufacturingPlatformDefinition.MatchMode.ALL,
            Set.of("ore", "metal"), 1.0D);

        assertTrue(allOreMetal.matches(cargo.good(
            id("test:raw_resource/cheap_low")).orElseThrow()));
        assertFalse(allOreMetal.matches(cargo.good(
            id("test:raw_resource/high_stock")).orElseThrow()));
    }

    @Test
    void buildsDeterministicCombinedPlanAndNeverDoubleSpendsOverlappingCosts() {
        CargoDataSet cargo = cargoData();
        var anyOre = new CargoManufacturingPlatformDefinition.StockCost(
            CargoManufacturingPlatformDefinition.MatchMode.ANY,
            Set.of("ore"), 18.0D);
        var allOreMetal = new CargoManufacturingPlatformDefinition.StockCost(
            CargoManufacturingPlatformDefinition.MatchMode.ALL,
            Set.of("ore", "metal"), 5.0D);
        Map<ResourceLocation, Double> inputStock = new LinkedHashMap<>();
        inputStock.put(id("test:raw_resource/high_stock"), 12.0D);
        inputStock.put(id("test:raw_resource/cheap_low"), 4.0D);
        inputStock.put(id("test:raw_resource/expensive"), 20.0D);
        inputStock.put(id("test:raw_resource/high_tech"), 50.0D);
        inputStock.put(id("test:raw_resource/no_stock"), 0.0D);

        var combined = CargoManufacturingMaterialMatcher.assess(
            recipeWithCosts(anyOre), cargo, inputStock);
        assertTrue(combined.sufficient());
        assertEquals(12.0D, combined.consumption().get(
            id("test:raw_resource/high_stock")));
        assertEquals(4.0D, combined.consumption().get(
            id("test:raw_resource/cheap_low")));
        assertEquals(2.0D, combined.consumption().get(
            id("test:raw_resource/expensive")));

        var overlapping = CargoManufacturingMaterialMatcher.assess(
            recipeWithCosts(new CargoManufacturingPlatformDefinition.StockCost(
                CargoManufacturingPlatformDefinition.MatchMode.ANY,
                Set.of("ore"), 10.0D), allOreMetal), cargo, inputStock);
        assertFalse(overlapping.sufficient());
        assertTrue(overlapping.costs().get(0).sufficient());
        assertFalse(overlapping.costs().get(1).sufficient());
        assertEquals(4.0D, overlapping.consumption().get(
            id("test:raw_resource/cheap_low")));
    }

    private static void assertInvalid(
        java.util.function.Consumer<JsonObject> mutation,
        CargoDataSet cargo,
        String expectedMessage
    ) {
        JsonObject json = definitionJson();
        mutation.accept(json);
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                CargoManufacturingPlatformDefinition.fromJson(DEFINITION_ID,
                    json, cargo));
        assertTrue(error.getMessage().contains(expectedMessage),
            error.getMessage());
    }

    private static JsonObject recipe(JsonObject definition) {
        return definition.getAsJsonArray("recipes").get(0).getAsJsonObject();
    }

    private static CargoManufacturingPlatformDefinition.Recipe recipeWithCosts(
        CargoManufacturingPlatformDefinition.StockCost... costs
    ) {
        return new CargoManufacturingPlatformDefinition.Recipe(
            "test_recipe", 0, "S", CONTAINER_ID,
            new CargoManufacturingPlatformDefinition.CurrencyCost(
                CURRENCY_ID, 0.0D), List.of(costs));
    }

    private static JsonObject definitionJson() {
        return JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "基础货柜制造台",
              "recipes": [{
                "id": "cargo_box_s_basic",
                "min_prosperity_level": 1,
                "required_license_level": "S",
                "cargo_container_definition": "test:maker/basic",
                "currency_cost": {
                  "currency": "cargoverse:void_byte",
                  "amount": 80.5
                },
                "stock_costs": [
                  { "match_mode": "any", "tags": ["stone"], "amount": 8.0 },
                  { "match_mode": "all", "tags": ["ore", "metal"], "amount": 10.0 }
                ]
              }]
            }
            """).getAsJsonObject();
    }

    private static CargoDataSet cargoData() {
        Map<ResourceLocation, JsonElement> goods = new LinkedHashMap<>();
        goods.put(id("test:raw_resource/high_stock"),
            good("High stock", 1, 5, "ore"));
        goods.put(id("test:raw_resource/cheap_low"),
            good("Cheap low", 1, 5, "ore", "metal"));
        goods.put(id("test:raw_resource/expensive"),
            good("Expensive", 1, 10, "ore"));
        goods.put(id("test:raw_resource/high_tech"),
            good("High tech", 2, 1, "ore"));
        goods.put(id("test:raw_resource/no_stock"),
            good("No stock", 0, 0, "ore"));
        goods.put(id("test:raw_resource/stone"),
            good("Stone", 0, 0, "stone"));
        return CargoDataSet.fromJson(goods,
            Map.of(CONTAINER_ID, JsonParser.parseString("""
                {
                  "schema_version": 1,
                  "template": "test:test/template",
                  "manufacturer": "test:maker",
                  "display_name": "Basic",
                  "size_class": "S",
                  "trade_currency": "cargoverse:void_byte",
                  "dispatch_points": 1,
                  "capacity": 10,
                  "empty_mass": 20.0,
                  "max_durability": 100.0,
                  "allowed_cargo_classes": []
                }
                """)),
            Map.of(id("test:maker"), JsonParser.parseString("""
                {
                  "schema_version": 1,
                  "code": "TEST",
                  "display_name": "Test Manufacturer",
                  "reputation": {
                    "levels": [{"level":0,"required_points":0,"display_name":"Neutral"}],
                    "trade_contribution":{"value_per_point":100,"supply_preferences":[]},
                    "signed_courier_bonus":{"buy_price_modifier":1,"sell_price_modifier":1}
                  }
                }
                """)));
    }

    private static JsonElement good(String name, int techLevel, int baseValue,
                                    String... tags) {
        String tagJson = java.util.Arrays.stream(tags)
            .map(tag -> "\"" + tag + "\"")
            .collect(java.util.stream.Collectors.joining(","));
        return JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "%s",
              "tech_level": %d,
              "tags": [%s],
              "trade_currency": "cargoverse:void_byte",
              "unit_mass": 1.0,
              "base_value": %d,
              "license_experience_per_unit": 1.0,
              "prosperity_experience_per_unit": 1.0,
              "base_integrity": 100.0,
              "transport_requirements": []
            }
            """.formatted(name, techLevel, tagJson, baseValue));
    }

    private static ResourceLocation id(String value) {
        return ResourceLocation.parse(value);
    }
}
