package cn.or15.cargoverse.trademap.marker;

import com.google.gson.JsonParser;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TradeMapStructureMarkerRulesTest {
    private static final ResourceLocation SOURCE = ResourceLocation.parse("test:rules");
    private static final ResourceLocation STRUCTURE = ResourceLocation.parse("test:structure");

    @AfterEach void clear() { TradeMapStructureMarkerRules.INSTANCE.apply(Map.of(), null, null); }

    @Test void malformedPriorityDoesNotSilentlyShadowAValidRule() {
        load("""
            {"entries":[
              {"structures":["test:structure"],"icon_set":"cargoverse:castle","priority":{}},
              {"structures":["test:structure"],"icon_set":"cargoverse:ruins","display_name":" Ruins "}
            ]}
            """);
        var result = TradeMapStructureMarkerRules.INSTANCE.resolve(STRUCTURE, null);
        assertEquals(ResourceLocation.parse("cargoverse:ruins"), result.iconSet());
        assertEquals("Ruins", result.displayName());
    }

    @Test void malformedHiddenFlagIsNotConvertedIntoAVisibleMarker() {
        load("""
            {"entries":[
              {"structures":["test:structure"],"icon_set":"cargoverse:castle","hidden":{}},
              {"structures":["test:structure"],"hidden":true}
            ]}
            """);
        assertFalse(TradeMapStructureMarkerRules.INSTANCE.resolve(STRUCTURE, null).visible());
    }

    private static void load(String json) {
        TradeMapStructureMarkerRules.INSTANCE.apply(Map.of(SOURCE, JsonParser.parseString(json)), null, null);
    }
}
