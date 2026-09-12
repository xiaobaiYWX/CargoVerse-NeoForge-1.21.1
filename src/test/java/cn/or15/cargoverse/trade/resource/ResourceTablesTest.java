package cn.or15.cargoverse.trade.resource;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class ResourceTablesTest {
    private static final ResourceLocation ID = id("test:resource/general/table");

    @Test void compilesConcreteGoodsAndSeparatesStockPolicy() {
        var definition = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[
               {"id":"tracked_ore","selector":{"match_mode":"all","tags":["ore"]},
                "create_inventory":true,"initial_amount":2,"capacity_per_good":20,"daily_restock_per_good":3},
               {"id":"stockless_wood","selector":{"match_mode":"any","tags":["wood"]},"create_inventory":false}],
             "acquisitions":[
               {"id":"stockless_food","selector":{"match_mode":"all","tags":["food"]},"create_inventory":false}]}
            """);
        var catalog = ResourceTables.fromJson(Map.of(ID, definition), goods()).resolve(ID).orElseThrow();
        assertEquals(java.util.Set.of(ORE, WOOD), catalog.saleGoods());
        assertEquals(Map.of(ORE, 2D), catalog.initialSaleInventory());
        assertEquals(java.util.Set.of(FOOD), catalog.acquisitionGoods());
        assertTrue(catalog.initialAcquisitionInventory().isEmpty());
    }

    @Test void rejectsOverlapsAndFieldsForbiddenForStocklessRules() {
        var overlap = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[{"id":"one","selector":{"match_mode":"any","tags":["ore","wood"]},"create_inventory":false},
                      {"id":"two","selector":{"match_mode":"all","tags":["ore"]},"create_inventory":false}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class, () -> ResourceTables.fromJson(Map.of(ID, overlap), goods()));

        var stocklessWithCapacity = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[{"id":"bad","selector":{"match_mode":"all","tags":["ore"]},
                       "create_inventory":false,"capacity_per_good":20}],"acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class, () -> ResourceTables.fromJson(Map.of(ID, stocklessWithCapacity), goods()));
    }

    @Test void allModeMeansContainsAllTagsRatherThanExactTagEquality() {
        var definition = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[{"id":"food","selector":{"match_mode":"all","tags":["food"]},"create_inventory":false}],
             "acquisitions":[]}
            """);
        assertEquals(java.util.Set.of(FOOD), ResourceTables.fromJson(Map.of(ID, definition), goods())
            .resolve(ID).orElseThrow().saleGoods());
    }

    @Test void rejectsUnknownFieldsInsteadOfSilentlyIgnoringTypos() {
        var unknownRuleField = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[{"id":"ore","selector":{"match_mode":"all","tags":["ore"]},
                       "create_inventory":false,"daily_restcok_per_good":3}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, unknownRuleField), goods()));

        var unknownSelectorField = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[{"id":"ore","selector":{"match_mode":"all","tags":["ore"],"tagz":[]},
                       "create_inventory":false}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, unknownSelectorField), goods()));
    }
}
