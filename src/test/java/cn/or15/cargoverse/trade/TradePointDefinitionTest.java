package cn.or15.cargoverse.trade;

import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradePointDefinitionTest {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("cargoverse", "resource/test");

    @Test
    void readsCoreSalesAndAcquisitionsSections() {
        TradePointDefinition definition = TradePointDefinition.fromJson(ID, JsonParser.parseString("""
            {
              "display_name": "Test",
              "sales": {
                "list_count_by_level": [2, 4],
                "resources": {
                  "ore": {"stock_max": 80}
                },
                "cargo_pool": {
                  "entries": [
                    {"cargo_definition": "cargoverse:test_cargo", "weight": 3}
                  ]
                }
              },
              "acquisitions": {
                "resources": {
                  "wood": {"inventory": {"enabled": true, "initial": 5, "max": 40}}
                }
              }
            }
            """).getAsJsonObject());

        assertEquals(2, definition.listCountForLevel(0));
        assertEquals(80, definition.outputResource("ore").stockMax());
        assertEquals(40, definition.inputResource("wood").inventory().max());
        assertEquals("cargoverse:test_cargo", definition.saleCargo().getFirst().cargoDefinitionId());
    }

    @Test
    void rejectsRemovedFlatFields() {
        assertThrows(JsonParseException.class, () -> TradePointDefinition.fromJson(ID,
            JsonParser.parseString("""
                {
                  "output_resources": {},
                  "sales": {},
                  "acquisitions": {}
                }
                """).getAsJsonObject()));
    }
}
