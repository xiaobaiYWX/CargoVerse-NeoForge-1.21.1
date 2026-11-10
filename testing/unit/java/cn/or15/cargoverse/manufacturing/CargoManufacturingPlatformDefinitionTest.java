package cn.or15.cargoverse.manufacturing;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.or15.cargoverse.cargo.data.CargoDataSet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.Map;

class CargoManufacturingPlatformDefinitionTest {
    private static final ResourceLocation DEFINITION_ID = ResourceLocation.parse("test:basic");

    @Test
    void rejectsOldOrInlineMaterialDefinitions() {
        var old = definitionJson();
        old.addProperty("schema_version", 2);
        assertInvalid(old, "Unsupported schema_version");
        var inline = definitionJson();
        recipe(inline).add("item_costs", JsonParser.parseString("[]"));
        assertInvalid(inline, "Unknown fields");
        var pricedCatalog = definitionJson();
        recipe(pricedCatalog).add("currency_cost", JsonParser.parseString("{\"currency\":\"cargoverse:void_byte\",\"amount\":1}"));
        assertInvalid(pricedCatalog, "Unknown fields");
        var unknown = definitionJson();
        unknown.addProperty("unknown", true);
        assertInvalid(unknown, "Unknown fields");
    }

    @Test
    void sharedRecipeControlsBothMaterialsAndPrintingFee() {
        var data = cargoData();
        var station =
                CargoManufacturingPlatformDefinition.fromJson(
                        DEFINITION_ID, definitionJson(), data);
        org.junit.jupiter.api.Assertions.assertEquals(
                16, station.recipes().getFirst().itemCosts().getFirst().count());
        var shared = manufacturingJson();
        shared.getAsJsonArray("item_costs").get(0).getAsJsonObject().addProperty("count", 32);
        shared.getAsJsonObject("blueprint_cost").addProperty("amount", 135);
        data.setManufacturingRecipes(Map.of(DEFINITION_ID, shared));
        var updated =
                CargoManufacturingPlatformDefinition.fromJson(
                        DEFINITION_ID, definitionJson(), data);
        org.junit.jupiter.api.Assertions.assertEquals(
                32, updated.recipes().getFirst().itemCosts().getFirst().count());
        org.junit.jupiter.api.Assertions.assertEquals(
                135, updated.recipes().getFirst().currencyCost().amount());
    }

    @Test
    void rejectsInvalidAndAmbiguousContainerBindingsWithoutReplacingPriorRecipes() {
        var data = cargoData();
        var other = ResourceLocation.parse("test:other");
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        data.setManufacturingRecipes(
                                Map.of(
                                        DEFINITION_ID,
                                        manufacturingJson(),
                                        other,
                                        manufacturingJson())));
        org.junit.jupiter.api.Assertions.assertEquals(1, data.manufacturingRecipeIds().size());
        var missing = manufacturingJson();
        missing.addProperty("container", "test:missing");
        assertThrows(
                IllegalArgumentException.class,
                () -> data.setManufacturingRecipes(Map.of(other, missing)));
        org.junit.jupiter.api.Assertions.assertEquals(1, data.manufacturingRecipeIds().size());
    }

    @Test
    void validatesIndependentIngredientsAndCounts() {
        var empty = manufacturingJson();
        empty.add("item_costs", JsonParser.parseString("[]"));
        assertThrows(
                IllegalArgumentException.class,
                () -> CargoManufacturingRecipes.parse(DEFINITION_ID, empty));
        var both = manufacturingJson();
        both.getAsJsonArray("item_costs")
                .get(0)
                .getAsJsonObject()
                .getAsJsonObject("ingredient")
                .addProperty("tag", "minecraft:planks");
        assertThrows(
                IllegalArgumentException.class,
                () -> CargoManufacturingRecipes.parse(DEFINITION_ID, both));
        var fraction = manufacturingJson();
        fraction.getAsJsonArray("item_costs").get(0).getAsJsonObject().addProperty("count", 1.5);
        assertThrows(
                IllegalArgumentException.class,
                () -> CargoManufacturingRecipes.parse(DEFINITION_ID, fraction));
    }

    private static JsonObject manufacturingJson() {
        return JsonParser.parseString(
                        """
{"schema_version":2,"container":"test:maker/basic","duration_ticks":400,"required_license":"S",
 "blueprint_cost":{"currency":"cargoverse:void_byte","amount":80},
 "item_costs":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":16}]}
""")
                .getAsJsonObject();
    }

    private static void assertInvalid(JsonObject json, String expected) {
        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                CargoManufacturingPlatformDefinition.fromJson(
                                        DEFINITION_ID, json, cargoData()));
        assertTrue(error.getMessage().contains(expected), error.getMessage());
    }

    private static CargoDataSet cargoData() {
        ResourceLocation container = ResourceLocation.parse("test:maker/basic");
        ResourceLocation manufacturer = ResourceLocation.parse("test:maker");
        var data =
                CargoDataSet.fromJson(
                        Map.of(
                                container,
                                JsonParser.parseString(
                                        """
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
                                          "allowed_cargo_classes": ["solid"]
                                        }
                                        """)),
                        Map.of(
                                manufacturer,
                                JsonParser.parseString(
                                        """
{
  "schema_version": 1,
  "code": "TEST",
  "display_name": "Test Manufacturer",
  "reputation": {
    "levels": [{"level":0,"required_points":0,"display_name":"Neutral","buy_price_modifier":1,"sell_price_modifier":1}],
    "trade_contribution":{"value_per_point":100,"cargo_class_preferences":{}}
  }
}
""")));
        data.setManufacturingRecipes(Map.of(DEFINITION_ID, manufacturingJson()));
        return data;
    }

    private static JsonObject recipe(JsonObject definition) {
        return definition.getAsJsonArray("recipes").get(0).getAsJsonObject();
    }

    private static JsonObject definitionJson() {
        return JsonParser.parseString(
                        """
                        {
                          "schema_version": 3,
                          "display_name": "Test",
                          "recipes": [{
                            "id": "test",
                            "min_prosperity_level": 0,
                            "required_license_level": "S",
                            "cargo_container_definition": "test:maker/basic"
                          }]
                        }
                        """)
                .getAsJsonObject();
    }
}
