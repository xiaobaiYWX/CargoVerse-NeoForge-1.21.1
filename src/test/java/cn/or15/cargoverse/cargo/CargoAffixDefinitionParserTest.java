package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoAffixDefinitionParserTest {
    private static final ResourceLocation OWNER = id("test/container");

    @Test
    void normalizesFragileParametersFromNewAffixSpec() {
        CargoAffixDefinition definition = CargoAffixDefinitionParser.parse(OWNER, spec("""
            {
              "id": "cargoverse:fragile",
              "speed_delta_threshold": 10.0,
              "damage_amount": 5.0
            }
            """));

        assertEquals(id("fragile"), definition.id());
        assertEquals("fragile", definition.type());
        assertEquals(10.0D, definition.params().get("speed_delta_threshold").getAsDouble());
        assertEquals(5.0D, definition.params().get("damage_amount").getAsDouble());
    }

    @Test
    void mapsLegacyTimeTickSpellingToRuntimeField() {
        CargoAffixDefinition definition = CargoAffixDefinitionParser.parse(OWNER, spec("""
            {
              "id": "cargoverse:time_limit",
              "time_tick": 600
            }
            """));

        assertEquals(600, definition.paramAsInt("time_limit_ticks", 0));
    }

    private static CargoAffixSpec spec(String json) {
        return CargoAffixSpec.fromJson(JsonParser.parseString(json).getAsJsonObject(), "test affix");
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", path);
    }
}
