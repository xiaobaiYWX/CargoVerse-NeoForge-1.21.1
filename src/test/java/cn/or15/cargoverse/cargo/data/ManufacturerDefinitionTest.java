package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ManufacturerDefinitionTest {
    @Test
    void parsesLevelsAndUsesOnlyTheHighestMatchingSupplyPriority() {
        ManufacturerDefinition definition = parse("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": "AUI",
              "reputation": {
                "levels": [
                  {"level": 0, "required_points": 0, "display_name": "Stranger"},
                  {"level": 1, "required_points": 100, "display_name": "Carrier"}
                ],
                "trade_contribution": {
                  "value_per_point": 100,
                  "supply_preferences": [
                    {"match_mode": "any", "tags": ["ore", "wood"], "priority": 1.25},
                    {"match_mode": "all", "tags": ["ore", "heavy"], "priority": 1.5}
                  ]
                },
                "signed_courier_bonus": {
                  "buy_price_modifier": 0.95,
                  "sell_price_modifier": 1.05
                }
              }
            }
            """);

        var contribution = definition.reputation().tradeContribution();
        assertEquals(15.0D, contribution.reputationFor(100, 10,
            Set.of("ore", "heavy")));
        assertEquals(12.5D, contribution.reputationFor(100, 10,
            Set.of("wood")));
        assertEquals(10.0D, contribution.reputationFor(100, 10,
            Set.of("unknown")));
        assertEquals(1, definition.reputation().levelFor(100).level());
        assertEquals(0.95D, definition.reputation().signedCourierBonus()
            .buyPriceModifier());
        assertEquals(1.05D, definition.reputation().signedCourierBonus()
            .sellPriceModifier());
    }

    @Test
    void rejectsTheRemovedTierSchema() {
        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class, () -> parse("""
                {"schema_version":1,"code":"AUI","display_name":"AUI",
                 "reputation":{"tiers":[]}}
                """));
        assertTrue(error.getMessage().contains("reputation.tiers"));
    }

    @Test
    void requiresContiguousLevelsBeginningAtZeroPoints() {
        assertThrows(IllegalArgumentException.class, () -> parse("""
            {"schema_version":1,"code":"AUI","display_name":"AUI",
             "reputation":{"levels":[
               {"level":1,"required_points":10,"display_name":"Bad"}
             ],"trade_contribution":{"value_per_point":100,"supply_preferences":[]},
             "signed_courier_bonus":{"buy_price_modifier":1,"sell_price_modifier":1}}}
            """));
    }

    private static ManufacturerDefinition parse(String json) {
        return ManufacturerDefinition.fromJson(
            ResourceLocation.parse("cargoverse:aui"),
            JsonParser.parseString(json).getAsJsonObject());
    }
}
