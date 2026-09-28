package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoManufacturingPlatformDefinitionTest {
    private static final ResourceLocation DEFINITION_ID =
        ResourceLocation.parse("test:basic");

    @Test
    void rejectsV1WithoutCompatibilityFallback() {
        JsonObject json = definitionJson();
        json.addProperty("schema_version", 1);
        assertInvalid(json, "v1 stock_costs are not supported");
    }

    @Test
    void rejectsUnknownFieldsAndEmptyMaterialListsBeforePublication() {
        JsonObject unknown = definitionJson();
        unknown.addProperty("unknown", true);
        assertInvalid(unknown, "Unknown fields");

        JsonObject empty = definitionJson();
        recipe(empty).add("item_costs", JsonParser.parseString("[]"));
        assertInvalid(empty, "item_costs must contain 1..8");
    }

    @Test
    void requiresExactlyOneItemIngredientSelector() {
        JsonObject json = definitionJson();
        recipe(json).getAsJsonArray("item_costs").get(0).getAsJsonObject()
            .getAsJsonObject("ingredient")
            .addProperty("tag", "minecraft:planks");
        assertInvalid(json, "exactly one of item or tag");
    }

    @Test
    void rejectsLegacyStockCostsField() {
        JsonObject json = definitionJson();
        recipe(json).remove("item_costs");
        recipe(json).add("stock_costs", JsonParser.parseString("[]"));
        assertInvalid(json, "Unknown fields");
    }

    private static void assertInvalid(JsonObject json, String expected) {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () ->
                CargoManufacturingPlatformDefinition.fromJson(DEFINITION_ID,
                    json, cargoData()));
        assertTrue(error.getMessage().contains(expected), error.getMessage());
    }

    private static CargoDataSet cargoData() {
        ResourceLocation container = ResourceLocation.parse("test:maker/basic");
        ResourceLocation manufacturer = ResourceLocation.parse("test:maker");
        return CargoDataSet.fromJson(Map.of(), Map.of(container,
            JsonParser.parseString("""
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
                """)), Map.of(manufacturer, JsonParser.parseString("""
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

    private static JsonObject recipe(JsonObject definition) {
        return definition.getAsJsonArray("recipes").get(0).getAsJsonObject();
    }

    private static JsonObject definitionJson() {
        return JsonParser.parseString("""
            {
              "schema_version": 2,
              "display_name": "Test",
              "recipes": [{
                "id": "test",
                "min_prosperity_level": 0,
                "required_license_level": "S",
                "cargo_container_definition": "test:maker/basic",
                "currency_cost": {
                  "currency": "cargoverse:void_byte",
                  "amount": 80
                },
                "item_costs": [{
                  "ingredient": { "item": "minecraft:iron_ingot" },
                  "count": 16
                }]
              }]
            }
            """).getAsJsonObject();
    }
}
