package cn.or15.cargoverse.trade.resource;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class ResourceTablesTest {
    private static final ResourceLocation ID = id("test:resource/general/table");

    @Test void acquisitionRemainsUnlimitedWhenDailyLimitIsAbsent() {
        var json = JsonParser.parseString("""
            {"schema_version":2,"sales":[],"acquisitions":[
              {"cargo_good":"cargoverse:agriculture/agriculture"}]}
            """).getAsJsonObject();
        var entry = ResourceTables.fromJson(Map.of(ID, json), goods())
            .resolve(ID).orElseThrow().acquisition(FOOD).orElseThrow();
        assertFalse(entry.dailyLimitEnabled());
        assertEquals(0, entry.dailyLimitPerGood());

        for (String field : java.util.List.of("selector", "id",
            "daily_limit_enabled", "daily_limit_per_good", "tags")) {
            var invalid = json.deepCopy();
            invalid.getAsJsonArray("acquisitions").get(0).getAsJsonObject()
                .addProperty(field, 0);
            assertThrows(IllegalArgumentException.class,
                () -> ResourceTables.fromJson(Map.of(ID, invalid), goods()),
                field);
        }
    }

    @Test void acquisitionDailyLimitIsOptionalStrictAndPerGood() {
        var limited = JsonParser.parseString("""
            {"schema_version":2,"sales":[],"acquisitions":[
              {"cargo_good":"cargoverse:agriculture/agriculture",
               "daily_limit":80,"price_multiplier":1.25}]}
            """).getAsJsonObject();
        var entry = ResourceTables.fromJson(Map.of(ID, limited), goods())
            .resolve(ID).orElseThrow().acquisition(FOOD).orElseThrow();
        assertTrue(entry.dailyLimitEnabled());
        assertEquals(80, entry.dailyLimitPerGood());
        assertEquals(1.25D, entry.priceMultiplier());

        for (int invalid : new int[]{0, -1}) {
            var copy = limited.deepCopy();
            copy.getAsJsonArray("acquisitions").get(0).getAsJsonObject()
                .addProperty("daily_limit", invalid);
            assertThrows(IllegalArgumentException.class,
                () -> ResourceTables.fromJson(Map.of(ID, copy), goods()));
        }
    }

    @Test void compilesExplicitGoodsAndSeparatesStockPolicy() {
        var definition = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[
               {"cargo_good":"cargoverse:raw_resource/ore",
                "inventory":{"initial":2,"capacity":20,"daily_restock":3},
                "price_multiplier":0.75},
               {"cargo_good":"cargoverse:raw_resource/wood"}],
             "acquisitions":[
               {"cargo_good":"cargoverse:agriculture/agriculture"}]}
            """);
        var catalog = ResourceTables.fromJson(Map.of(ID, definition), goods())
            .resolve(ID).orElseThrow();
        assertEquals(java.util.Set.of(ORE, WOOD), catalog.saleGoods());
        assertEquals(Map.of(ORE, 2D), catalog.initialSaleInventory());
        assertEquals(0.75D, catalog.sale(ORE).orElseThrow().priceMultiplier());
        assertEquals(1.0D, catalog.sale(WOOD).orElseThrow().priceMultiplier());
        assertEquals(java.util.Set.of(FOOD), catalog.acquisitionGoods());
        assertEquals(1.0D, catalog.acquisition(FOOD).orElseThrow().priceMultiplier());
    }

    @Test void rejectsDuplicatesOverlapAndMalformedInventory() {
        var duplicate = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[{"cargo_good":"cargoverse:raw_resource/ore"},
                      {"cargo_good":"cargoverse:raw_resource/ore"}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, duplicate), goods()));

        var overlap = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[{"cargo_good":"cargoverse:raw_resource/ore"}],
             "acquisitions":[{"cargo_good":"cargoverse:raw_resource/ore"}]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, overlap), goods()));

        var badInventory = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[{"cargo_good":"cargoverse:raw_resource/ore",
                        "inventory":{"initial":21,"capacity":20,"daily_restock":3}}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, badInventory), goods()));
    }

    @Test void rejectsUnknownReservedAndLegacySelectors() {
        var unknown = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[{"cargo_good":"cargoverse:raw_resource/missing"}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, unknown), goods()));

        var legacy = JsonParser.parseString("""
            {"schema_version":2,
             "sales":[{"cargo_good":"cargoverse:raw_resource/ore",
                        "selector":{"match_mode":"all","tags":["ore"]}}],
             "acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, legacy), goods()));
    }

    @Test void rejectsWrongSchemaAndPriceMultipliersOutsideRange() {
        var old = JsonParser.parseString("""
            {"schema_version":1,"sales":[],"acquisitions":[]}
            """);
        assertThrows(IllegalArgumentException.class,
            () -> ResourceTables.fromJson(Map.of(ID, old), goods()));

        for (double multiplier : new double[]{-0.01D, 1000.01D}) {
            var invalid = JsonParser.parseString("""
                {"schema_version":2,
                 "sales":[{"cargo_good":"cargoverse:raw_resource/ore"}],
                 "acquisitions":[]}
                """).getAsJsonObject();
            invalid.getAsJsonArray("sales").get(0).getAsJsonObject()
                .addProperty("price_multiplier", multiplier);
            assertThrows(IllegalArgumentException.class,
                () -> ResourceTables.fromJson(Map.of(ID, invalid), goods()));
        }
    }
}
