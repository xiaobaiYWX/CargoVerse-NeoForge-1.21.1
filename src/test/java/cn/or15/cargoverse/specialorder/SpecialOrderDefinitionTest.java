package cn.or15.cargoverse.specialorder;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SpecialOrderDefinitionTest {
    private static final ResourceLocation ID = ResourceLocation.parse(
        "test:sample_transfer");

    @Test
    void parsesIndependentConstraintsAndDifficultyRewards() {
        SpecialOrderDefinition definition = SpecialOrderDefinition.fromJson(
            ID, validJson());

        assertEquals("地质样本转运", definition.displayName());
        assertEquals("深层地质样本",
            definition.shipment().cargoDisplayName());
        assertEquals(200.0D, definition.shipment().totalMass());
        assertEquals(5.8D, definition.difficultyScore(2_800), 0.00001D);
        var rewards = definition.rewards().resolve(
            definition.difficultyScore(2_800));
        assertEquals(632, rewards.voidBytes());
        assertEquals(3, rewards.items().getFirst().count());
        assertEquals(34_800, definition.timeLimitTicks(2_800));
        assertEquals(SpecialOrderConstraintSpec.TIME_LIMIT,
            definition.constraints().getFirst().type());
    }

    @Test
    void rejectsLegacyCargoAndContainerDesignFields() {
        for (String field : new String[]{"cargo_good", "cargo_units",
            "capacity", "dispatch_points", "special_designs",
            "design_defects"}) {
            var json = validJson();
            json.addProperty(field, "legacy");
            assertThrows(IllegalArgumentException.class,
                () -> SpecialOrderDefinition.fromJson(ID, json), field);
        }
    }

    @Test
    void requiresAtLeastOneConcreteDestinationDefinition() {
        var json = validJson();
        json.getAsJsonObject("destination").add("trade_point_definitions",
            JsonParser.parseString("[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SpecialOrderDefinition.fromJson(ID, json));
    }

    @Test
    void rejectsOrdinaryCargoAffixesInSpecialOrders() {
        var json = validJson();
        json.getAsJsonObject("shipment").add("transport_affixes",
            JsonParser.parseString("[]"));
        assertThrows(IllegalArgumentException.class,
            () -> SpecialOrderDefinition.fromJson(ID, json));
    }

    @Test
    void supportsOrdersWithoutATimeLimit() {
        var json = validJson();
        var constraints = json.getAsJsonArray("constraints");
        constraints.remove(0);
        SpecialOrderDefinition definition = SpecialOrderDefinition.fromJson(ID,
            json);
        assertEquals(0, definition.timeLimitTicks(2_800));
    }

    @Test
    void supportsEveryOrdinaryCargoBehaviorAsAnIndependentTaskConstraint() {
        var json = validJson();
        var constraints = json.getAsJsonArray("constraints");
        for (String type : new String[]{"moisture_proof", "cold_proof",
            "keep_upright", "fragile", "cold_chain", "height_limit",
            "light_sensitive", "radioactive", "flammable"}) {
            constraints.add(JsonParser.parseString("""
                {
                  "type": "cargoverse:%s",
                  "difficulty_bonus": 2,
                  "parameters": {}
                }
                """.formatted(type)));
        }

        SpecialOrderDefinition definition = SpecialOrderDefinition.fromJson(
            ID, json);
        var runtimeConstraints = definition.constraints().stream()
            .filter(SpecialOrderConstraintSpec.CargoAffixConstraint.class::isInstance)
            .map(SpecialOrderConstraintSpec.CargoAffixConstraint.class::cast)
            .toList();
        assertEquals(9, runtimeConstraints.size());
        for (SpecialOrderConstraintSpec.CargoAffixConstraint constraint
            : runtimeConstraints) {
            assertNotNull(constraint.runtimeDefinition());
            assertEquals(constraint.type(), constraint.runtimeDefinition().id());
            assertInstanceOf(SpecialOrderConstraintSpec.CargoAffixConstraint.class,
                SpecialOrderConstraintSpec.read(constraint.write()));
        }
    }

    private static com.google.gson.JsonObject validJson() {
        return JsonParser.parseString("""
            {
              "schema_version": 1,
              "display_name": "地质样本转运",
              "shipment": {
                "template": "cargoverse:cargo/special/sample",
                "container_display_name": "科研样本 SP 货柜",
                "cargo_display_name": "深层地质样本",
                "cargo_class": "research_sample",
                "total_mass": 200,
                "initial_integrity": 100
              },
              "destination": {
                "trade_point_definitions": ["cargoverse:resource/research/lab"],
                "min_distance": 1000,
                "max_distance": 8000
              },
              "difficulty": {
                "base": 1,
                "distance_per_1000_blocks": 1
              },
              "constraints": [
                {
                  "type": "cargoverse:time_limit",
                  "difficulty_bonus": 1,
                  "parameters": {
                    "base_ticks": 18000,
                    "ticks_per_1000_blocks": 6000
                  }
                },
                {
                  "type": "cargoverse:minimum_integrity",
                  "difficulty_bonus": 1,
                  "parameters": {"minimum":75}
                }
              ],
              "rewards": {
                "void_bytes": 400,
                "license_experience": 20,
                "manufacturer_reputation": 5,
                "items": [
                  {"item":"minecraft:diamond","base_count":2,
                   "scale_with_difficulty":true}
                ],
                "reward_curve": [
                  {"difficulty":0,"multiplier":1},
                  {"difficulty":5,"multiplier":1.5},
                  {"difficulty":10,"multiplier":2}
                ]
              }
            }
            """).getAsJsonObject();
    }
}
