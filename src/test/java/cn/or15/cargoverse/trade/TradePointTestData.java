package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TradePointTestData {
    public static final String ORE = "cargoverse:raw_resource/ore";
    public static final String WOOD = "cargoverse:raw_resource/wood";
    public static final String FOOD = "cargoverse:agriculture/agriculture";
    public static final ResourceLocation TABLE = id("test:resource/general/test");
    private TradePointTestData() {}
    public static ResourceLocation id(String value) { return ResourceLocation.parse(value); }
    public static JsonObject json(String raw) { return JsonParser.parseString(raw).getAsJsonObject(); }
    public static JsonObject config() {
        return json("""
            {"schema_version":1,"manufacturer":"cargoverse:rex",
             "display_name":"直接显示的名称","node_role":"resource_site",
             "ticks_per_day":24000,"tech_level":2,
             "prosperity":{"initial_level":0,"upgrade_experience":[30,80,180,400,800]},
             "activity":{"initial_activity":0,"expected_daily_trade_value":1000,"max_daily_load":2,
               "input_trade_weight":1,"output_trade_weight":1,"response_rate":0.25},
             "pricing":{"buy_price_multiplier":1,"sell_price_multiplier":1,
               "dynamic_price":{"enabled":false,"min_modifier":0.7,"max_modifier":1.3,
                 "trade_step":0.03,"daily_recovery_step":0.05}},
             "resource_table":"test:resource/general/test","modules":{}}
            """);
    }
    public static TradePointDefinition definition() { return definition(config()); }
    public static TradePointDefinition definition(JsonObject json) { return TradePointDefinition.fromJson(TABLE, json); }
    public static TradePointResourceCatalog catalog() {
        return new TradePointResourceCatalog(
            java.util.List.of(new TradePointResourceCatalog.SaleEntry("ore", id(ORE), true, 0, 160, 4)),
            java.util.List.of(new TradePointResourceCatalog.AcquisitionEntry("food", id(FOOD), true, 0, 120, 3, false)));
    }
    public static JsonObject good(int tech, int value, String... tags) {
        var result = json("""
            {"schema_version":1,"display_name":"测试货物","tech_level":0,"tags":[],
             "trade_currency":"cargoverse:void_byte","unit_mass":2,"base_value":10,
             "license_experience_per_unit":1,"prosperity_experience_per_unit":0.5,
             "base_integrity":100,"transport_requirements":[]}
            """);
        result.addProperty("tech_level", tech); result.addProperty("base_value", value);
        for (var tag : tags) result.getAsJsonArray("tags").add(tag);
        return result;
    }
    public static CargoDataSet data(Map<ResourceLocation, JsonElement> goods) {
        return CargoDataSet.fromJson(goods, Map.of(), Map.of());
    }
    public static CargoDataSet goods() {
        return data(Map.of(id(ORE), good(1,10,"ore"), id(WOOD), good(1,10,"wood"), id(FOOD), good(1,10,"food")));
    }
    public static Map<ResourceLocation,JsonElement> bundled(String directory) throws Exception {
        var root = Path.of("src/main/resources/data/cargoverse", directory);
        Map<ResourceLocation,JsonElement> result = new LinkedHashMap<>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                String path = root.relativize(file).toString().replace('\\','/');
                result.put(id("cargoverse:" + path.substring(0,path.length()-5)), JsonParser.parseString(Files.readString(file)));
            }
        }
        return result;
    }
}
