package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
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
    ResourceLocation resourceTable, Map<String, ModuleDefinition> modules, TradePointSupplyTable supplyTable) {
    public TradePointDefinition(ResourceLocation id, ResourceLocation manufacturer, String displayName,
        String nodeRole, long ticksPerDay, int techLevel, Prosperity prosperityConfig, Pricing pricing, ResourceLocation resourceTable, Map<String, ModuleDefinition> modules) {
        this(id, manufacturer, displayName, nodeRole, ticksPerDay, techLevel, prosperityConfig,
            pricing, resourceTable, modules, null);
    }
    public static final String DIRECTORY = "trade_points/trade_points_definitions";
    public static final long DEFAULT_TICKS_PER_DAY = 24000;
    private static final Set<String> MODULE_IDS =
        Set.of(RegistrationPointDefinition.MODULE, CargoManufacturingOfferService.MODULE_ID);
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
            "output_resources", "consumed_resources", "cargo_sale", "upgrade_list_count",
            "inventory_profile", "production_pools")) {
            if (json.has(removed)) throw new IllegalArgumentException("Removed trade point field " + removed + " in " + id);
        }
        JsonObject p = object(json, "prosperity", context);
        List<Integer> requirements = new ArrayList<>();
        for (JsonElement value : CargoDataJson.optionalArray(p, "upgrade_experience", context)) {
            JsonObject number = new JsonObject(); number.add("value", value);
            requirements.add(integer(number, "value", 1, Integer.MAX_VALUE, context));
        }
        if (requirements.size() > 100) throw new IllegalArgumentException("Too many prosperity levels in " + context);
        int initialLevel = integer(p, "initial_level", 0, json.has("supply_table") ? 100 : requirements.size(), context);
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
        ResourceLocation resourceTable = CargoDataJson.requiredResourceLocation(json, "resource_table", context);
        Map<String, ModuleDefinition> modules = modules(object(json, "modules", context), json.has("supply_table") ? 100 : requirements.size(), context);
        return new TradePointDefinition(id,
            manufacturer(json, context),
            CargoDataJson.requiredString(json, "display_name", context),
            CargoDataJson.requiredString(json, "node_role", context), integer(json, "ticks_per_day", 1, Integer.MAX_VALUE, context),
            integer(json, "tech_level", 0, Integer.MAX_VALUE, context), prosperity, pricing, resourceTable, modules);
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
            null, Map.of());
    }
    TradePointDefinition withSupplyTable(TradePointSupplyTable table) {
        if (initialProsperityLevel() > table.stages().size()
            || (manufacturer != null) != !table.repeatable().isEmpty()) {
            throw new IllegalArgumentException("Supply table does not match station levels or affiliation: " + id);
        }
        if (modules.values().stream().anyMatch(module -> module.minProsperityLevel() > table.stages().size())) {
            throw new IllegalArgumentException("A trade-point module cannot be reached through supply: " + id);
        }
        return new TradePointDefinition(id, manufacturer, displayName, nodeRole, ticksPerDay, techLevel,
            prosperityConfig, pricing, resourceTable, modules, table);
    }
    public int initialProsperityLevel() { return prosperityConfig.initialLevel(); }
    public int maxProsperityLevel() { return supplyTable == null ? prosperityConfig.upgradeExperience().size() : supplyTable.stages().size(); }
    public int prosperityRequirementForNextLevel(int level) { return level >= prosperityConfig.upgradeExperience().size() ? Integer.MAX_VALUE : prosperityConfig.upgradeExperience().get(Math.max(0, level)); }
    public record Prosperity(int initialLevel, List<Integer> upgradeExperience) { public Prosperity { upgradeExperience = List.copyOf(upgradeExperience); } }
    public record Pricing(boolean dynamicEnabled,
        double minModifier, double maxModifier, double tradeStep, double dailyRecoveryStep) {}
    public record ModuleDefinition(int minProsperityLevel, List<DefinitionCandidate> definitionsPool) {
        public ModuleDefinition { definitionsPool = List.copyOf(definitionsPool); }
    }
    public record DefinitionCandidate(int weight, ResourceLocation definition) {}
    static boolean isSupportedModule(String id) {
        return MODULE_IDS.contains(id);
    }

    private static Map<String, ModuleDefinition> modules(JsonObject json, int maxLevel, String context) {
        Map<String, ModuleDefinition> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String moduleId = entry.getKey();
            if (!isSupportedModule(moduleId)) {
                throw new IllegalArgumentException("Unsupported module " + moduleId + " in " + context);
            }
            if (!entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException("Module " + moduleId + " must be an object in " + context);
            }
            JsonObject module = entry.getValue().getAsJsonObject();
            int minLevel = integer(module, "min_prosperity_level", 0, maxLevel, context);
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
