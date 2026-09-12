package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Data-pack definition of a trade point's independent sale and acquisition catalogues. */
public record ResourceTableDefinition(ResourceLocation id, List<SaleRule> sales,
                                      List<AcquisitionRule> acquisitions) {
    public static final String DIRECTORY = "trade_points/resource_tables";
    public static final int MAX_RULES_PER_SIDE = 256;

    public ResourceTableDefinition {
        Objects.requireNonNull(id, "id");
        sales = List.copyOf(sales);
        acquisitions = List.copyOf(acquisitions);
        if (sales.size() > MAX_RULES_PER_SIDE || acquisitions.size() > MAX_RULES_PER_SIDE) {
            throw new IllegalArgumentException("Too many rules in resource table " + id);
        }
    }

    public static ResourceTableDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "resource table " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        reject(json, context, "lines", "production_lines", "inputs", "outputs");
        allowOnly(json, context, "schema_version", "sales", "acquisitions");
        return new ResourceTableDefinition(id, parseSales(array(json, "sales", context), context),
            parseAcquisitions(array(json, "acquisitions", context), context));
    }

    private static List<SaleRule> parseSales(JsonArray rows, String context) {
        List<SaleRule> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement element : rows) {
            JsonObject row = row(element, "sales", context);
            String id = ruleId(row, ids, context);
            boolean tracked = bool(row, "create_inventory", context);
            ResourceTagSelector selector = ResourceTagSelector.fromJson(object(row, "selector", context), context + " rule " + id);
            if (!tracked) {
                reject(row, context, "initial_amount", "capacity_per_good", "daily_restock_per_good");
                allowOnly(row, context, "id", "selector", "create_inventory");
                result.add(new SaleRule(id, selector, false, 0, 0, 0));
            } else {
                allowOnly(row, context, "id", "selector", "create_inventory",
                    "initial_amount", "capacity_per_good", "daily_restock_per_good");
                result.add(new SaleRule(id, selector, true,
                    number(row, "initial_amount", 0, 1e15, context),
                    number(row, "capacity_per_good", Double.MIN_NORMAL, 1e15, context),
                    number(row, "daily_restock_per_good", 0, 1e15, context)));
            }
        }
        return result;
    }

    private static List<AcquisitionRule> parseAcquisitions(JsonArray rows, String context) {
        List<AcquisitionRule> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement element : rows) {
            JsonObject row = row(element, "acquisitions", context);
            String id = ruleId(row, ids, context);
            boolean tracked = bool(row, "create_inventory", context);
            ResourceTagSelector selector = ResourceTagSelector.fromJson(object(row, "selector", context), context + " rule " + id);
            if (!tracked) {
                reject(row, context, "initial_amount", "capacity_per_good", "daily_consumption_per_good", "accept_when_full");
                allowOnly(row, context, "id", "selector", "create_inventory");
                result.add(new AcquisitionRule(id, selector, false, 0, 0, 0, true));
            } else {
                allowOnly(row, context, "id", "selector", "create_inventory",
                    "initial_amount", "capacity_per_good",
                    "daily_consumption_per_good", "accept_when_full");
                result.add(new AcquisitionRule(id, selector, true,
                    number(row, "initial_amount", 0, 1e15, context),
                    number(row, "capacity_per_good", Double.MIN_NORMAL, 1e15, context),
                    number(row, "daily_consumption_per_good", 0, 1e15, context),
                    bool(row, "accept_when_full", context)));
            }
        }
        return result;
    }

    private static String ruleId(JsonObject row, Set<String> ids, String context) {
        String id = CargoDataJson.requiredString(row, "id", context);
        if (!id.matches("[a-z0-9_.-]+") || !ids.add(id)) {
            throw new IllegalArgumentException("Invalid or duplicate resource rule ID '" + id + "' in " + context);
        }
        return id;
    }

    private static JsonObject row(JsonElement element, String side, String context) {
        if (!element.isJsonObject()) throw new IllegalArgumentException(side + " entries must be objects in " + context);
        return element.getAsJsonObject();
    }
    private static JsonArray array(JsonObject json, String key, String context) {
        if (!json.has(key) || !json.get(key).isJsonArray()) throw new IllegalArgumentException("Expected array " + key + " in " + context);
        return json.getAsJsonArray(key);
    }
    private static JsonObject object(JsonObject json, String key, String context) {
        if (!json.has(key) || !json.get(key).isJsonObject()) throw new IllegalArgumentException("Expected object " + key + " in " + context);
        return json.getAsJsonObject(key);
    }
    private static boolean bool(JsonObject json, String key, String context) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive() || !json.getAsJsonPrimitive(key).isBoolean())
            throw new IllegalArgumentException("Expected boolean " + key + " in " + context);
        return json.get(key).getAsBoolean();
    }
    private static double number(JsonObject json, String key, double min, double max, String context) {
        return CargoDataJson.requiredDouble(json, key, min, max, context);
    }
    private static void reject(JsonObject json, String context, String... fields) {
        for (String field : fields) if (json.has(field))
            throw new IllegalArgumentException("Field " + field + " is not allowed in " + context);
    }
    private static void allowOnly(JsonObject json, String context, String... fields) {
        Set<String> allowed = Set.of(fields);
        json.keySet().stream().filter(field -> !allowed.contains(field)).findFirst()
            .ifPresent(field -> {
                throw new IllegalArgumentException("Unknown field " + field + " in " + context);
            });
    }

    private static void validateStockPolicy(String id, ResourceTagSelector selector,
                                            boolean createInventory,
                                            double initialAmount,
                                            double capacityPerGood,
                                            double dailyChangePerGood) {
        if (id == null || id.isBlank() || selector == null
            || !Double.isFinite(initialAmount) || initialAmount < 0.0D
            || !Double.isFinite(capacityPerGood) || capacityPerGood < 0.0D
            || !Double.isFinite(dailyChangePerGood) || dailyChangePerGood < 0.0D) {
            throw new IllegalArgumentException("Invalid resource stock policy for " + id);
        }
        if (createInventory) {
            if (capacityPerGood <= 0.0D || initialAmount > capacityPerGood) {
                throw new IllegalArgumentException("Invalid tracked resource inventory for " + id);
            }
        } else if (initialAmount != 0.0D || capacityPerGood != 0.0D
            || dailyChangePerGood != 0.0D) {
            throw new IllegalArgumentException("Stockless resource rule contains inventory values for " + id);
        }
    }

    public record SaleRule(String id, ResourceTagSelector selector, boolean createInventory,
                           double initialAmount, double capacityPerGood, double dailyRestockPerGood) {
        public SaleRule {
            validateStockPolicy(id, selector, createInventory, initialAmount,
                capacityPerGood, dailyRestockPerGood);
        }
    }
    public record AcquisitionRule(String id, ResourceTagSelector selector, boolean createInventory,
                                  double initialAmount, double capacityPerGood,
                                  double dailyConsumptionPerGood, boolean acceptWhenFull) {
        public AcquisitionRule {
            validateStockPolicy(id, selector, createInventory, initialAmount,
                capacityPerGood, dailyConsumptionPerGood);
            if (!createInventory && !acceptWhenFull) {
                throw new IllegalArgumentException("Stockless acquisition rules always accept goods: " + id);
            }
        }
    }
}
