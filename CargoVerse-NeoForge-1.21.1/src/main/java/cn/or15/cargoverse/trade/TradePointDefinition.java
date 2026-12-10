package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import cn.or15.cargoverse.trade.resource.TradePointSupplyTable;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Configuration only; concrete trade goods belong to the persisted resource-table catalog. */
public record TradePointDefinition(ResourceLocation id, ResourceLocation manufacturer, String displayName,
    String nodeRole, long ticksPerDay,
    int techLevel, Prosperity prosperityConfig, Pricing pricing,
    ResourceLocation resourceTable, RegistrationPointDefinition registration, TradePointSupplyTable supplyTable) {
    public static final long DEFAULT_TICKS_PER_DAY = 24000;

    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "trade point " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        String[] path = id.getPath().split("/", -1);
        if (path.length < 3 || !Set.of("resource", "factory", "market").contains(path[0])
            || Arrays.stream(path).anyMatch(String::isEmpty)) throw new IllegalArgumentException("Expected type/category/name trade point ID: " + id);
        for (String removed : List.of("sales", "acquisitions", "initial_level", "upgrade_experience", "dynamic_economy",
            "output_resources", "consumed_resources", "cargo_sale", "upgrade_list_count",
            "inventory_profile", "production_pools", "resource_table", "supply_table", "modules")) {
            if (json.has(removed)) throw new IllegalArgumentException("Removed trade point field " + removed + " in " + id);
        }
        JsonObject p = object(json, "prosperity", context);
        List<Integer> requirements = new ArrayList<>();
        for (JsonElement value : CargoDataJson.optionalArray(p, "upgrade_experience", context)) {
            JsonObject number = new JsonObject(); number.add("value", value);
            requirements.add(integer(number, "value", 1, Integer.MAX_VALUE, context));
        }
        if (requirements.size() > 100) throw new IllegalArgumentException("Too many prosperity levels in " + context);
        int initialLevel = integer(p, "initial_level", 0, 100, context);
        Prosperity prosperity = new Prosperity(initialLevel, requirements);
        JsonObject price = object(json, "pricing", context), dynamic = object(price, "dynamic_price", context);
        for (String removed : List.of("buy_price_multiplier", "sell_price_multiplier")) {
            if (price.has(removed)) {
                throw new IllegalArgumentException("Removed pricing field " + removed + " in " + id);
            }
        }
        double priceMin = optionalNumber(dynamic, "min_modifier", 0.7, 0, 1000, context);
        Pricing pricing = new Pricing(bool(dynamic, "enabled", context),
            priceMin, optionalNumber(dynamic, "max_modifier", 1.3, priceMin, 1000, context),
            optionalNumber(dynamic, "trade_step", 0.03, 0, 1000, context),
            optionalNumber(dynamic, "daily_recovery_step", 0.05, 0, 1000, context));
        var registration = json.has("registration")
            ? RegistrationPointDefinition.fromJson(id, object(json, "registration", context)) : null;
        return new TradePointDefinition(id,
            manufacturer(json, context),
            CargoDataJson.requiredString(json, "display_name", context),
            CargoDataJson.requiredString(json, "node_role", context), integer(json, "ticks_per_day", 1, Integer.MAX_VALUE, context),
            integer(json, "tech_level", 0, Integer.MAX_VALUE, context), prosperity, pricing, id, registration, null);
    }
    public void validateResourceTable(ResourceTables tables) {
        if (resourceTable != null && tables.get(resourceTable).isEmpty())
            throw new IllegalArgumentException("Unknown resource table " + resourceTable + " in " + id);
    }
    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(id, null,
            id.toString(), "resource_site", DEFAULT_TICKS_PER_DAY, 0,
            new Prosperity(0, List.of(30,80,180,400,800)),
            new Pricing(false,0.7,1.3,0.03,0.05),
            null, null, null);
    }
    TradePointDefinition withSupplyTable(TradePointSupplyTable table) {
        if (initialProsperityLevel() > table.stages().size()
            || (manufacturer != null) != !table.repeatable().isEmpty()) {
            throw new IllegalArgumentException("Supply table does not match station levels or affiliation: " + id);
        }
        return new TradePointDefinition(id, manufacturer, displayName, nodeRole, ticksPerDay, techLevel,
            prosperityConfig, pricing, resourceTable, registration, table);
    }
    public int initialProsperityLevel() { return prosperityConfig.initialLevel(); }
    public int maxProsperityLevel() { return supplyTable == null ? prosperityConfig.upgradeExperience().size() : supplyTable.stages().size(); }
    public int prosperityRequirementForNextLevel(int level) { return level >= prosperityConfig.upgradeExperience().size() ? Integer.MAX_VALUE : prosperityConfig.upgradeExperience().get(Math.max(0, level)); }
    public record Prosperity(int initialLevel, List<Integer> upgradeExperience) { public Prosperity { upgradeExperience = List.copyOf(upgradeExperience); } }
    public record Pricing(boolean dynamicEnabled,
        double minModifier, double maxModifier, double tradeStep, double dailyRecoveryStep) {}
    private static int integer(JsonObject j,String k,int min,int max,String c) { return CargoDataJson.requiredInt(j,k,min,max,c); }
    private static double number(JsonObject j,String k,double min,double max,String c) { return CargoDataJson.requiredDouble(j,k,min,max,c); }
    private static double optionalNumber(JsonObject j,String k,double fallback,double min,double max,String c) { return j.has(k) ? number(j,k,min,max,c) : Math.max(min,fallback); }
    private static boolean bool(JsonObject j,String k,String c) {
        if (!j.has(k) || !j.get(k).isJsonPrimitive() || !j.getAsJsonPrimitive(k).isBoolean()) throw new IllegalArgumentException("Expected boolean " + k + " in " + c);
        return j.get(k).getAsBoolean();
    }
    private static JsonObject object(JsonObject j,String k,String c) {
        if (!j.has(k) || !j.get(k).isJsonObject()) throw new IllegalArgumentException("Expected object " + k + " in " + c);
        return j.getAsJsonObject(k);
    }
    private static ResourceLocation manufacturer(JsonObject json,
                                                 String context) {
        String raw = CargoDataJson.requiredString(json, "manufacturer",
            context);
        if (raw.equals("none")) return null;
        if (!raw.contains(":")) {
            throw new IllegalArgumentException("manufacturer must be 'none' or a namespaced resource ID in "
                + context + ": " + raw);
        }
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            throw new IllegalArgumentException("Invalid manufacturer in "
                + context + ": " + raw);
        }
        return id;
    }
}
