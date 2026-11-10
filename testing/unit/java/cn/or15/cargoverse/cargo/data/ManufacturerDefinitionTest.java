package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ManufacturerDefinitionTest {
    @Test
    void parsesLevelPriceBenefitsAndCargoClassSupplyPriority() {
        ManufacturerDefinition definition = parse("""
            {
              "schema_version": 1,
              "code": "AUI",
              "display_name": "AUI",
              "reputation": {
                "levels": [
                  {"level": 0, "required_points": 0, "display_name": "Stranger", "buy_price_modifier": 1, "sell_price_modifier": 1},
                  {"level": 1, "required_points": 100, "display_name": "Carrier", "buy_price_modifier": 0.95, "sell_price_modifier": 1.05}
                ],
                "trade_contribution": {
                  "value_per_point": 100,
                  "cargo_class_preferences": {"raw_resource": 1.5}
                }
              }
            }
            """);

        var contribution = definition.reputation().tradeContribution();
        assertEquals(15.0D, contribution.reputationFor(100, 10,
            cn.or15.cargoverse.trade.CargoClass.RAW_RESOURCE));
        assertEquals(10.0D, contribution.reputationFor(100, 10,
            cn.or15.cargoverse.trade.CargoClass.AGRICULTURE));
        assertEquals(1, definition.reputation().levelFor(100).level());
        assertEquals(0.95D, definition.reputation().levelFor(100)
            .buyPriceModifier());
        assertEquals(1.05D, definition.reputation().levelFor(100)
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
               {"level":1,"required_points":10,"display_name":"Bad","buy_price_modifier":1,"sell_price_modifier":1}
             ],"trade_contribution":{"value_per_point":100,"cargo_class_preferences":{}}}}
            """));
    }

    @Test
    void rejectsAReputationLevelThatDoesNotImproveTradeBenefits() {
        assertThrows(IllegalArgumentException.class, () -> parse("""
            {"schema_version":1,"code":"AUI","display_name":"AUI",
             "reputation":{"levels":[
               {"level":0,"required_points":0,"display_name":"Neutral","buy_price_modifier":1,"sell_price_modifier":1},
               {"level":1,"required_points":10,"display_name":"Same","buy_price_modifier":1,"sell_price_modifier":1}
             ],"trade_contribution":{"value_per_point":100,"cargo_class_preferences":{}}}}
            """));
    }

    private static ManufacturerDefinition parse(String json) {
        return ManufacturerDefinition.fromJson(
            ResourceLocation.parse("cargoverse:aui"),
            JsonParser.parseString(json).getAsJsonObject());
    }
}
