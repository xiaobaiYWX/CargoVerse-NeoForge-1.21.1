package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.production.ProductionLinePools;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Configuration only; concrete inventory identities belong to persisted runtime production bindings. */
public record TradePointDefinition(ResourceLocation id, ResourceLocation manufacturer, String displayName,
    String nodeRole, long ticksPerDay,
    int techLevel, Prosperity prosperityConfig, Activity activityConfig, Pricing pricing,
    InventoryProfile inventoryProfile, List<PoolReference> productionPools, Map<String, ModuleDefinition> modules) {
    public static final String DIRECTORY = "trade_points/trade_points_definitions";
    public static final long DEFAULT_TICKS_PER_DAY = 24000;
    public TradePointDefinition {
        productionPools = List.copyOf(productionPools);
        modules = Collections.unmodifiableMap(new LinkedHashMap<>(modules));
    }
    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "trade point " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        String[] path = id.getPath().split("/", -1);
        if (path.length < 3 || !Set.of("resource", "factory", "market").contains(path[0])
            || Arrays.stream(path).anyMatch(String::isEmpty)) throw new IllegalArgumentException("Expected type/category/name trade point ID: " + id);
        for (String removed : List.of("sales", "acquisitions", "initial_level", "upgrade_experience", "dynamic_economy",
            "output_resources", "consumed_resources", "cargo_sale", "shop_definitions", "upgrade_list_count")) {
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
        JsonObject m = object(a, "production_multiplier", context);
        double min = number(m, "min", 0, 1000, context);
        Activity activity = new Activity(number(a, "initial_activity", 0, 1, context),
            number(a, "expected_daily_trade_value", Double.MIN_NORMAL, 1e15, context),
            number(a, "max_daily_load", 0, 1000, context), number(a, "input_trade_weight", 0, 1000, context),
            number(a, "output_trade_weight", 0, 1000, context), number(a, "response_rate", 0, 1, context),
            min, number(m, "max", min, 1000, context));
        JsonObject price = object(json, "pricing", context), dynamic = object(price, "dynamic_price", context);
        double priceMin = optionalNumber(dynamic, "min_modifier", 0.7, 0, 1000, context);
        Pricing pricing = new Pricing(number(price, "buy_price_multiplier", 0, 1000, context),
            number(price, "sell_price_multiplier", 0, 1000, context), bool(dynamic, "enabled", context),
            priceMin, optionalNumber(dynamic, "max_modifier", 1.3, priceMin, 1000, context),
            optionalNumber(dynamic, "trade_step", 0.03, 0, 1000, context),
            optionalNumber(dynamic, "daily_recovery_step", 0.05, 0, 1000, context));
        JsonObject inventory = object(json, "inventory_profile", context);
        InventoryProfile profile = new InventoryProfile(slots(object(inventory, "input_slots", context), context),
            slots(object(inventory, "output_slots", context), context));
        List<PoolReference> pools = new ArrayList<>();
        for (JsonElement element : array(json, "production_pools", context)) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("production_pools entries must be objects in " + context);
            JsonObject ref = element.getAsJsonObject();
            ResourceLocation pool = CargoDataJson.requiredResourceLocation(ref, "pool", context);
            String mode = CargoDataJson.requiredString(ref, "mode", context);
            List<String> lines = new ArrayList<>();
            int draws = 0;
            if (mode.equals("fixed")) {
                if (ref.has("draw_count")) throw new IllegalArgumentException("fixed pool cannot specify draw_count");
                for (JsonElement line : array(ref, "line_ids", context)) {
                    if (!line.isJsonPrimitive() || !line.getAsJsonPrimitive().isString()
                        || !line.getAsString().matches("[a-z0-9_.-]+")) throw new IllegalArgumentException("Invalid line_ids in " + context);
                    if (lines.contains(line.getAsString())) throw new IllegalArgumentException("Duplicate fixed line ID in " + context);
                    lines.add(line.getAsString());
                }
            } else if (mode.equals("random")) {
                if (ref.has("line_ids")) throw new IllegalArgumentException("random pool cannot specify line_ids");
                draws = integer(ref, "draw_count", 0, 1024, context);
            } else throw new IllegalArgumentException("Unknown production pool mode " + mode + " in " + context);
            pools.add(new PoolReference(pool, mode.equals("fixed"), lines, draws));
        }
        if (pools.size() > 256 || pools.stream().mapToLong(ref -> ref.fixed() ? ref.lineIds().size() : ref.drawCount()).sum() > 1024)
            throw new IllegalArgumentException("Too many requested production lines in " + context);
        Map<String, ModuleDefinition> modules = modules(object(json, "modules", context), prosperity, context);
        return new TradePointDefinition(id,
            manufacturer(json, context),
            CargoDataJson.requiredString(json, "display_name", context),
            CargoDataJson.requiredString(json, "node_role", context), integer(json, "ticks_per_day", 1, Integer.MAX_VALUE, context),
            integer(json, "tech_level", 0, Integer.MAX_VALUE, context), prosperity, activity, pricing, profile, pools, modules);
    }
    public void validatePools(ProductionLinePools pools) {
        for (var ref : productionPools) {
            var pool = pools.get(ref.pool()).orElseThrow(() -> new IllegalArgumentException("Unknown production pool " + ref.pool() + " in " + id));
            for (String line : ref.lineIds()) if (pool.lines().stream().noneMatch(value -> value.id().equals(line)))
                throw new IllegalArgumentException("Unknown fixed line " + ref.pool() + "#" + line + " in " + id);
        }
    }
    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(id, null,
            id.toString(), "resource_site", DEFAULT_TICKS_PER_DAY, 0,
            new Prosperity(0, List.of(30,80,180,400,800)), new Activity(0,1000,2,1,1,0.25,0.8,1.5),
            new Pricing(1,1,false,0.7,1.3,0.03,0.05),
            new InventoryProfile(new Slots(0,120,0.25), new Slots(0,160,0.25)), List.of(), Map.of());
    }
    public int initialProsperityLevel() { return prosperityConfig.initialLevel(); }
    public double initialActivity() { return activityConfig.initialActivity(); }
    public int maxProsperityLevel() { return prosperityConfig.upgradeExperience().size(); }
    public int prosperityRequirementForNextLevel(int level) { return level >= maxProsperityLevel() ? Integer.MAX_VALUE : prosperityConfig.upgradeExperience().get(Math.max(0, level)); }
    public double inputCapacity(int level) { return inventoryProfile.inputSlots().capacity(level); }
    public double outputCapacity(int level) { return inventoryProfile.outputSlots().capacity(level); }
    public record Prosperity(int initialLevel, List<Integer> upgradeExperience) { public Prosperity { upgradeExperience = List.copyOf(upgradeExperience); } }
    public record Activity(double initialActivity, double expectedDailyTradeValue, double maxDailyLoad,
        double inputTradeWeight, double outputTradeWeight, double responseRate, double minMultiplier, double maxMultiplier) {}
    public record Pricing(double buyPriceMultiplier, double sellPriceMultiplier, boolean dynamicEnabled,
        double minModifier, double maxModifier, double tradeStep, double dailyRecoveryStep) {}
    public record Slots(int slotCount, double capacityPerSlot, double capacityGrowthPerLevel) {
        public double capacity(int level) { return capacityPerSlot * (1 + Math.max(0, level) * capacityGrowthPerLevel); }
    }
    public record InventoryProfile(Slots inputSlots, Slots outputSlots) {}
    public record PoolReference(ResourceLocation pool, boolean fixed, List<String> lineIds, int drawCount) {
        public PoolReference { lineIds = List.copyOf(lineIds); }
    }
    public record ModuleDefinition(int minProsperityLevel, List<DefinitionCandidate> definitionsPool) {
        public ModuleDefinition { definitionsPool = List.copyOf(definitionsPool); }
    }
    public record DefinitionCandidate(int weight, ResourceLocation definition) {}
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
    private static Slots slots(JsonObject j, String c) { return new Slots(integer(j,"slot_count",0,256,c), number(j,"capacity_per_slot",0,1e9,c),number(j,"capacity_growth_per_level",0,1000,c)); }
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
