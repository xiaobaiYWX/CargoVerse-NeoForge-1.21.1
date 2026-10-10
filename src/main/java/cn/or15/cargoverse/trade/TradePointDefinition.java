package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Configuration only; concrete trade goods belong to the persisted resource-table catalog. */
public record TradePointDefinition(ResourceLocation id, ResourceLocation manufacturer, String displayName,
    String nodeRole, long ticksPerDay,
    int techLevel, Prosperity prosperityConfig, Activity activityConfig, Pricing pricing,
    ResourceLocation resourceTable, Map<String, ModuleDefinition> modules,
    SpecialOrdersModule specialOrders) {
    public static final String DIRECTORY = "trade_points/trade_points_definitions";
    public static final String SPECIAL_ORDERS_MODULE = "special_orders";
    public static final long DEFAULT_TICKS_PER_DAY = 24000;
    public TradePointDefinition {
        modules = Collections.unmodifiableMap(new LinkedHashMap<>(modules));
    }
    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "trade point " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        String[] path = id.getPath().split("/", -1);
        if (path.length < 3 || !Set.of("resource", "factory", "market").contains(path[0])
            || Arrays.stream(path).anyMatch(String::isEmpty)) throw new IllegalArgumentException("Expected type/category/name trade point ID: " + id);
        for (String removed : List.of("sales", "acquisitions", "initial_level", "upgrade_experience", "dynamic_economy",
            "output_resources", "consumed_resources", "cargo_sale", "shop_definitions", "upgrade_list_count",
            "inventory_profile", "production_pools")) {
            if (json.has(removed)) throw new IllegalArgumentException("Removed trade point field " + removed + " in " + id);
        }
        JsonObject p = object(json, "prosperity", context);
        List<Integer> requirements = new ArrayList<>();
        for (JsonElement value : array(p, "upgrade_experience", context)) {
            JsonObject number = new JsonObject(); number.add("value", value);
            requirements.add(integer(number, "value", 1, Integer.MAX_VALUE, context));
        }
        if (requirements.size() > 100) throw new IllegalArgumentException("Too many prosperity levels in " + context);
        Prosperity prosperity = new Prosperity(integer(p, "initial_level", 0, requirements.size(), context), requirements);
        JsonObject a = object(json, "activity", context);
        for (String removed : List.of("activity_window_days", "expected_daily_trades", "activity_step", "restock_quantity_range")) {
            if (a.has(removed)) throw new IllegalArgumentException("Removed activity field " + removed + " in " + context);
        }
        if (a.has("production_multiplier")) throw new IllegalArgumentException("Removed activity field production_multiplier in " + context);
        Activity activity = new Activity(number(a, "initial_activity", 0, 1, context),
            number(a, "expected_daily_trade_value", Double.MIN_NORMAL, 1e15, context),
            number(a, "max_daily_load", 0, 1000, context), number(a, "input_trade_weight", 0, 1000, context),
            number(a, "output_trade_weight", 0, 1000, context), number(a, "response_rate", 0, 1, context));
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
        ResourceLocation resourceTable = CargoDataJson.requiredResourceLocation(json, "resource_table", context);
        JsonObject moduleDefinitions = object(json, "modules", context);
        Map<String, ModuleDefinition> modules = modules(moduleDefinitions,
            prosperity, context);
        SpecialOrdersModule specialOrders = specialOrders(moduleDefinitions,
            prosperity, context);
        return new TradePointDefinition(id,
            manufacturer(json, context),
            CargoDataJson.requiredString(json, "display_name", context),
            CargoDataJson.requiredString(json, "node_role", context), integer(json, "ticks_per_day", 1, Integer.MAX_VALUE, context),
            integer(json, "tech_level", 0, Integer.MAX_VALUE, context), prosperity,
            activity, pricing, resourceTable, modules, specialOrders);
    }
    public void validateResourceTable(ResourceTables tables) {
        if (resourceTable != null && tables.get(resourceTable).isEmpty())
            throw new IllegalArgumentException("Unknown resource table " + resourceTable + " in " + id);
    }
    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(id, null,
            id.toString(), "resource_site", DEFAULT_TICKS_PER_DAY, 0,
            new Prosperity(0, List.of(30,80,180,400,800)), new Activity(0,1000,2,1,1,0.25),
            new Pricing(false,0.7,1.3,0.03,0.05),
            null, Map.of(), null);
    }
    public int initialProsperityLevel() { return prosperityConfig.initialLevel(); }
    public double initialActivity() { return activityConfig.initialActivity(); }
    public int maxProsperityLevel() { return prosperityConfig.upgradeExperience().size(); }
    public int prosperityRequirementForNextLevel(int level) { return level >= maxProsperityLevel() ? Integer.MAX_VALUE : prosperityConfig.upgradeExperience().get(Math.max(0, level)); }
    public record Prosperity(int initialLevel, List<Integer> upgradeExperience) { public Prosperity { upgradeExperience = List.copyOf(upgradeExperience); } }
    public record Activity(double initialActivity, double expectedDailyTradeValue, double maxDailyLoad,
        double inputTradeWeight, double outputTradeWeight, double responseRate) {}
    public record Pricing(boolean dynamicEnabled,
        double minModifier, double maxModifier, double tradeStep, double dailyRecoveryStep) {}
    public record ModuleDefinition(int minProsperityLevel, List<DefinitionCandidate> definitionsPool) {
        public ModuleDefinition { definitionsPool = List.copyOf(definitionsPool); }
    }
    public record DefinitionCandidate(int weight, ResourceLocation definition) {}
    public record SpecialOrdersModule(int offerSlots,
                                      List<SpecialOrderCandidate> orders) {
        public SpecialOrdersModule {
            orders = List.copyOf(orders);
        }
    }
    public record SpecialOrderCandidate(int weight, ResourceLocation order,
                                        int minProsperityLevel) {
        public boolean availableAt(int prosperityLevel) {
            return prosperityLevel >= minProsperityLevel;
        }
    }
    private static Map<String, ModuleDefinition> modules(JsonObject json, Prosperity prosperity, String context) {
        if (json.size() > 64) throw new IllegalArgumentException("Too many modules in " + context);
        Map<String, ModuleDefinition> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String moduleId = entry.getKey();
            if (!moduleId.matches("[a-z0-9_.-]+")) {
                throw new IllegalArgumentException("Invalid module ID " + moduleId + " in " + context);
            }
            if (!entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException("Module " + moduleId + " must be an object in " + context);
            }
            if (SPECIAL_ORDERS_MODULE.equals(moduleId)) continue;
            JsonObject module = entry.getValue().getAsJsonObject();
            int minLevel = integer(module, "min_prosperity_level", 0, prosperity.upgradeExperience().size(), context);
            List<DefinitionCandidate> candidates = new ArrayList<>();
            Set<ResourceLocation> seen = new HashSet<>();
            long totalWeight = 0L;
            for (JsonElement element : array(module, "definitions_pool", context)) {
                if (!element.isJsonObject()) {
                    throw new IllegalArgumentException("definitions_pool entries must be objects for module "
                        + moduleId + " in " + context);
                }
                JsonObject candidate = element.getAsJsonObject();
                int weight = integer(candidate, "weight", 0, 1_000_000, context);
                ResourceLocation definition = CargoDataJson.requiredResourceLocation(candidate, "definition", context);
                if (!seen.add(definition)) {
                    throw new IllegalArgumentException("Duplicate definition " + definition + " in module "
                        + moduleId + " of " + context);
                }
                totalWeight += weight;
                candidates.add(new DefinitionCandidate(weight, definition));
            }
            if (candidates.isEmpty() || candidates.size() > 256 || totalWeight <= 0L) {
                throw new IllegalArgumentException("Module " + moduleId
                    + " requires 1..256 definitions and at least one positive weight in " + context);
            }
            result.put(moduleId, new ModuleDefinition(minLevel, candidates));
        }
        return result;
    }
    private static SpecialOrdersModule specialOrders(JsonObject modules,
                                                      Prosperity prosperity,
                                                      String context) {
        if (!modules.has(SPECIAL_ORDERS_MODULE)) return null;
        JsonElement value = modules.get(SPECIAL_ORDERS_MODULE);
        if (!value.isJsonObject()) {
            throw new IllegalArgumentException("Module " + SPECIAL_ORDERS_MODULE
                + " must be an object in " + context);
        }
        JsonObject module = value.getAsJsonObject();
        if (module.has("definitions_pool")) {
            throw new IllegalArgumentException("Removed definitions_pool from module "
                + SPECIAL_ORDERS_MODULE + " in " + context);
        }
        if (module.has("min_prosperity_level")) {
            throw new IllegalArgumentException("min_prosperity_level belongs to each order in module "
                + SPECIAL_ORDERS_MODULE + " of " + context);
        }
        int offerSlots = integer(module, "offer_slots", 1, 5, context);
        List<SpecialOrderCandidate> orders = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        long totalWeight = 0L;
        for (JsonElement element : array(module, "orders", context)) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("orders entries must be objects for module "
                    + SPECIAL_ORDERS_MODULE + " in " + context);
            }
            JsonObject row = element.getAsJsonObject();
            ResourceLocation order = CargoDataJson.requiredResourceLocation(row,
                "order", context);
            int minLevel = integer(row, "min_prosperity_level", 0,
                prosperity.upgradeExperience().size(), context);
            int weight = integer(row, "weight", 1, 1_000_000, context);
            if (!seen.add(order)) {
                throw new IllegalArgumentException("Duplicate order " + order
                    + " in module " + SPECIAL_ORDERS_MODULE + " of " + context);
            }
            orders.add(new SpecialOrderCandidate(weight, order, minLevel));
            totalWeight += weight;
        }
        if (orders.isEmpty() || orders.size() > 256 || totalWeight <= 0L) {
            throw new IllegalArgumentException("Module " + SPECIAL_ORDERS_MODULE
                + " requires 1..256 orders and positive weights in " + context);
        }
        return new SpecialOrdersModule(offerSlots, orders);
    }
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
    private static JsonArray array(JsonObject j,String k,String c) {
        if (!j.has(k) || !j.get(k).isJsonArray()) throw new IllegalArgumentException("Expected array " + k + " in " + c);
        return j.getAsJsonArray(k);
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
