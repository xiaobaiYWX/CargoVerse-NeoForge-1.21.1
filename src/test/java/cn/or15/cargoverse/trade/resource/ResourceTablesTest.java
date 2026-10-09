package cn.or15.cargoverse.trade.resource;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class ResourceTablesTest {
    private static final ResourceLocation ID = id("test:resource/general/table");

    @Test void acquisitionRulesRemainUnlimitedWhenDailyLimitIsAbsent() {
        var json = JsonParser.parseString("""
            {"schema_version":1,"sales":[],"acquisitions":[
              {"id":"food","selector":{"match_mode":"all","tags":["food"]}}]}
            """).getAsJsonObject();
        assertEquals(java.util.Set.of(FOOD), ResourceTables.fromJson(Map.of(ID, json), goods())
            .resolve(ID).orElseThrow().acquisitionGoods());
        for (String field : java.util.List.of("create_inventory", "initial_amount", "capacity_per_good",
            "daily_consumption_per_good", "accept_when_full")) {
            var invalid = json.deepCopy();
            invalid.getAsJsonArray("acquisitions").get(0).getAsJsonObject().addProperty(field, 0);
            assertThrows(IllegalArgumentException.class,
                () -> ResourceTables.fromJson(Map.of(ID, invalid), goods()), field);
        }
        var overlap = json.deepCopy();
        var sale = json.getAsJsonArray("acquisitions").get(0).getAsJsonObject().deepCopy();
        sale.addProperty("create_inventory", false);
        overlap.getAsJsonArray("sales").add(sale);
        assertThrows(IllegalArgumentException.class, () -> ResourceTables.fromJson(Map.of(ID, overlap), goods()));
    }

    @Test void acquisitionDailyLimitIsOptionalStrictAndPerGood() {
        var limited = JsonParser.parseString("""
            {"schema_version":1,"sales":[],"acquisitions":[
              {"id":"food","selector":{"match_mode":"all","tags":["food"]},
               "daily_limit_enabled":true,"daily_limit_per_good":80,
               "price_multiplier":1.25}]}
            """).getAsJsonObject();
        var entry = ResourceTables.fromJson(Map.of(ID, limited), goods())
            .resolve(ID).orElseThrow().acquisition(FOOD).orElseThrow();
        assertTrue(entry.dailyLimitEnabled());
        assertEquals(80, entry.dailyLimitPerGood());
        assertEquals(1.25D, entry.priceMultiplier());

        var disabledWithValue = limited.deepCopy();
        disabledWithValue.getAsJsonArray("acquisitions").get(0)
            .getAsJsonObject().addProperty("daily_limit_enabled", false);
        assertThrows(IllegalArgumentException.class, () ->
            ResourceTables.fromJson(Map.of(ID, disabledWithValue), goods()));

        var enabledWithoutValue = limited.deepCopy();
        enabledWithoutValue.getAsJsonArray("acquisitions").get(0)
            .getAsJsonObject().remove("daily_limit_per_good");
        assertThrows(IllegalArgumentException.class, () ->
            ResourceTables.fromJson(Map.of(ID, enabledWithoutValue), goods()));
    }

    @Test void compilesConcreteGoodsAndSeparatesStockPolicy() {
        var definition = JsonParser.parseString("""
            {"schema_version":1,
             "sales":[
               {"id":"tracked_ore","selector":{"match_mode":"all","tags":["ore"]},
                "create_inventory":true,"initial_amount":2,"capacity_per_good":20,"daily_restock_per_good":3,
                "price_multiplier":0.75},
               {"id":"stockless_wood","selector":{"match_mode":"any","tags":["wood"]},"create_inventory":false}],
             "acquisitions":[
               {"id":"food","selector":{"match_mode":"all","tags":["food"]}}]}
            """);
        var catalog = ResourceTables.fromJson(Map.of(ID, definition), goods()).resolve(ID).orElseThrow();
        assertEquals(java.util.Set.of(ORE, WOOD), catalog.saleGoods());
        assertEquals(Map.of(ORE, 2D), catalog.initialSaleInventory());
        assertEquals(0.75D, catalog.sale(ORE).orElseThrow().priceMultiplier());
        assertEquals(1.0D, catalog.sale(WOOD).orElseThrow().priceMultiplier());
        assertEquals(java.util.Set.of(FOOD), catalog.acquisitionGoods());
        assertEquals("food", catalog.acquisition(FOOD).orElseThrow().ruleId());
        assertEquals(1.0D, catalog.acquisition(FOOD).orElseThrow().priceMultiplier());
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

    @Test void rejectsPriceMultipliersOutsideSupportedRange() {
        for (double multiplier : new double[]{-0.01D, 1000.01D}) {
            var invalid = JsonParser.parseString("""
                {"schema_version":1,
                 "sales":[{"id":"ore","selector":{"match_mode":"all","tags":["ore"]},
                           "create_inventory":false}],
                 "acquisitions":[]}
                """).getAsJsonObject();
            invalid.getAsJsonArray("sales").get(0).getAsJsonObject()
                .addProperty("price_multiplier", multiplier);
            assertThrows(IllegalArgumentException.class,
                () -> ResourceTables.fromJson(Map.of(ID, invalid), goods()));
        }
    }
}
