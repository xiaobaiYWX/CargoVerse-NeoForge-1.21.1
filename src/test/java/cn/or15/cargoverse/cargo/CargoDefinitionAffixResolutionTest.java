package cn.or15.cargoverse.cargo;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDefinitionAffixResolutionTest {
    private static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath("cargoverse", "test/box");

    @Test
    void usesCargoTypeDefaultsAndAppliesContainerBlockList() {
        CargoValueConstants constants = constants("""
            "electronics": [
              { "id": "moisture_proof", "damage_per_second": 2.0 },
              { "id": "fragile", "speed_delta_threshold": 10.0, "damage_amount": 5.0 }
            ]
            """);

        CargoDefinition definition = definition(constants, """
            "blocked_affixes": ["cargoverse:moisture_proof"],
            "base_affixes": [
              { "id": "moisture_proof", "damage_per_second": 9.0 }
            ],
            "cargo_type": {
              "electronics": {
                "template": "cargoverse:test/electronics_template",
                "weight": 2
              }
            }
            """);

        assertEquals(List.of("moisture_proof"), definition.blockedAffixes());
        assertEquals(List.of("moisture_proof"), definition.baseAffixes());
        assertEquals(List.of("fragile", "moisture_proof"), definition.variant("electronics").affixes());
        assertEquals("cargoverse:test/template", definition.template().toString());
        assertEquals("cargoverse:test/electronics_template", definition.template("electronics").toString());
        assertEquals(
            "cargoverse:test/electronics_template",
            CargoInstanceSnapshot.capture(definition, "electronics", 10.0D, "", 0).templateId()
        );
        assertEquals(5.0D, definition.affixDefinition("electronics", "fragile").params().get("damage_amount").getAsDouble());
        assertEquals(9.0D, definition.affixDefinition("electronics", "moisture_proof").params().get("damage_per_second").getAsDouble());
    }

    @Test
    void rejectsRemovedInlineAffixesField() {
        CargoValueConstants constants = constants("""
            "electronics": [{ "id": "moisture_proof", "damage_per_second": 2.0 }]
            """);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            definition(constants, """
              "cargo_type": {
                "electronics": {
                  "weight": 1,
                  "affixes": []
                }
              }
              """));

        assertTrue(error.getMessage().contains("is no longer supported"));
    }

    @Test
    void rejectsDuplicateDefaultAffixes() {
        assertThrows(IllegalArgumentException.class, () -> constants("""
            "electronics": [
              { "id": "fragile" },
              { "id": "cargoverse:fragile" }
            ]
            """));
    }

    @Test
    void cargoTypeUsesRootTemplateWhenNoOverrideExists() {
        CargoDefinition definition = definition(constants(""), """
            "cargo_type": {
              "electronics": { "weight": 1 }
            }
            """);

        assertEquals(definition.template(), definition.template("electronics"));
    }

    @Test
    void rejectsFinalAffixCountAboveLimit() {
        CargoValueConstants constants = constants("""
            "electronics": [
              { "id": "time_limit" },
              { "id": "moisture_proof" },
              { "id": "cold_proof" },
              { "id": "keep_upright" },
              { "id": "fragile" }
            ]
            """);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () ->
            definition(constants, """
              "base_affixes": [
                { "id": "cold_chain" }
              ],
              "cargo_type": {
                "electronics": { "weight": 1 }
              }
              """));

        assertTrue(error.getMessage().contains("Final affix count"));
    }

    private static CargoValueConstants constants(String affixes) {
        return CargoValueConstants.fromJson(JsonParser.parseString("""
            {
              "cargo_type_constant": {
                "electronics": {
                  "base_mass": 10,
                  "base_buy_price": 100,
                  "base_sell_price": 120,
                  "license_experience": 5,
                  "trade_point_experience": 5
                }
              },
              "cargo_level_constant": {
                "S": { "cargo_units": 10 }
              },
              "cargo_type_affixes": {
                %s
              }
            }
            """.formatted(affixes)).getAsJsonObject());
    }

    private static CargoDefinition definition(CargoValueConstants constants, String body) {
        return CargoDefinition.fromJson(DEFINITION_ID, JsonParser.parseString("""
            {
              "template": "cargoverse:test/template",
              "cargo_level": "S",
              %s
            }
            """.formatted(body)).getAsJsonObject(), constants);
    }
}
