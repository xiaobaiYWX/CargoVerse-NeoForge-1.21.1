package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.trade.production.*;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.nio.file.*;
import java.util.*;

/** Small independent fixtures for the new definition and frozen runtime schemas. */
public final class TradePointTestData {
    public static final String ORE = "cargoverse:raw_resource/ore";
    public static final String WOOD = "cargoverse:raw_resource/wood";
    public static final String FOOD = "cargoverse:agriculture/agriculture";
    public static final ResourceLocation POOL = id("test:resource/general/test");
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
               "input_trade_weight":1,"output_trade_weight":1,"response_rate":0.25,
               "production_multiplier":{"min":0.8,"max":1.5}},
             "pricing":{"buy_price_multiplier":1,"sell_price_multiplier":1,
               "dynamic_price":{"enabled":false,"min_modifier":0.7,"max_modifier":1.3,
                 "trade_step":0.03,"daily_recovery_step":0.05}},
             "inventory_profile":{
               "input_slots":{"slot_count":4,"capacity_per_slot":120,"capacity_growth_per_level":0.25},
               "output_slots":{"slot_count":3,"capacity_per_slot":160,"capacity_growth_per_level":0.25}},
             "production_pools":[],"modules":{}}
            """);
    }
    public static TradePointDefinition definition() { return definition(config()); }
    public static TradePointDefinition definition(JsonObject json) { return TradePointDefinition.fromJson(POOL,json); }
    public static JsonObject good(int tech,int value,String... tags) {
        var result = json("""
            {"schema_version":1,"display_name":"测试货物","tech_level":0,"tags":[],
             "trade_currency":"cargoverse:enderite","unit_mass":2,"base_value":10,
             "license_experience_per_unit":1,"prosperity_experience_per_unit":0.5,
             "base_integrity":100,"transport_requirements":[]}
            """);
        result.addProperty("tech_level",tech); result.addProperty("base_value",value);
        for (var tag : tags) result.getAsJsonArray("tags").add(tag);
        return result;
    }
    public static CargoDataSet data(Map<ResourceLocation,JsonElement> goods) {
        return CargoDataSet.fromJson(goods,Map.of(),Map.of(),Set.of(id("cargoverse:enderite")));
    }
    public static CargoDataSet goods() {
        return data(Map.of(id(ORE),good(1,10,"ore"),id(WOOD),good(1,10,"wood"),id(FOOD),good(1,10,"food")));
    }
    public static Map<ResourceLocation,JsonElement> bundled(String directory) throws Exception {
        var root = Path.of("src/main/resources/data/cargoverse",directory);
        Map<ResourceLocation,JsonElement> result = new LinkedHashMap<>();
        try (var files = Files.walk(root)) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                String path = root.relativize(file).toString().replace('\\','/');
                result.put(id("cargoverse:"+path.substring(0,path.length()-5)),JsonParser.parseString(Files.readString(file)));
            }
        }
        return result;
    }
    public static ResolvedProductionLine resolved(String localId,String output,double amount,String input,double rate) {
        return new ResolvedProductionLine(POOL,localId,"测试产线",new ProductionLineDefinition.Output(id(output),amount),
            input == null ? List.of() : List.of(new ResolvedProductionLine.Input(id(input),rate,amount*rate)));
    }
    public static TradePointProductionLayout layout() {
        return new TradePointProductionLayout(List.of(resolved("ore",ORE,4,FOOD,0.75)));
    }
    public static JsonObject line(String localId,String output,double weight,String... inputTags) {
        var result = json("""
            {"id":"test","display_name":"产线名称","weight":1,"min_prosperity_level":0,"tech_level":0,
             "output":{"cargo_good":"cargoverse:raw_resource/ore","amount":12},"inputs":[]}
            """);
        result.addProperty("id",localId); result.addProperty("weight",weight);
        result.getAsJsonObject("output").addProperty("cargo_good",output);
        for (var tag : inputTags) {
            var input = json("""
                {"consumption_rate":1,"selector":{"match_mode":"any","tags":[],"min_tech_level":0,"max_tech_level":10}}
                """);
            input.getAsJsonObject("selector").getAsJsonArray("tags").add(tag);
            result.getAsJsonArray("inputs").add(input);
        }
        return result;
    }
    public static JsonObject pool(JsonObject... lines) {
        var value = json("{\"schema_version\":1,\"lines\":[]}");
        for (var line : lines) value.getAsJsonArray("lines").add(line);
        return value;
    }
    public static JsonObject fixed(String... lines) {
        var ref = json("{\"pool\":\""+POOL+"\",\"mode\":\"fixed\",\"line_ids\":[]}");
        for (var line : lines) ref.getAsJsonArray("line_ids").add(line);
        return ref;
    }
    public static JsonObject random(int count) {
        return json("{\"pool\":\""+POOL+"\",\"mode\":\"random\",\"draw_count\":"+count+"}");
    }
}
