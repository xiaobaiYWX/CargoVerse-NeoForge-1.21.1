package cn.or15.cargoverse.trade.resource;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Data-pack definition of a trade point's explicit sale and acquisition catalogues. */
public record ResourceTableDefinition(ResourceLocation id, List<SaleRule> sales,
                                      List<AcquisitionRule> acquisitions) {
    public static final String DIRECTORY = "trade_points/resource_tables";
    public static final int SCHEMA_VERSION = 2;
    public static final int MAX_RULES_PER_SIDE = 256;
    public static final double MAX_PRICE_MULTIPLIER = 1000.0D;

    public ResourceTableDefinition {
        Objects.requireNonNull(id, "id");
        sales = List.copyOf(sales);
        acquisitions = List.copyOf(acquisitions);
        if (sales.size() > MAX_RULES_PER_SIDE || acquisitions.size() > MAX_RULES_PER_SIDE) {
            throw new IllegalArgumentException("Too many entries in resource table " + id);
        }
    }

    public static ResourceTableDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "resource table " + id;
        int version = CargoDataJson.requiredInt(json, "schema_version", 1,
            Integer.MAX_VALUE, context);
        if (version != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported schema_version " + version
                + " in " + context + "; expected " + SCHEMA_VERSION);
        }
        allowOnly(json, context, "schema_version", "sales", "acquisitions");
        return new ResourceTableDefinition(id,
            parseSales(array(json, "sales", context), context),
            parseAcquisitions(array(json, "acquisitions", context), context));
    }

    private static List<SaleRule> parseSales(JsonArray rows, String context) {
        List<SaleRule> result = new ArrayList<>();
        Set<ResourceLocation> goods = new HashSet<>();
        for (JsonElement element : rows) {
            JsonObject row = row(element, "sales", context);
            allowOnly(row, context, "cargo_good", "price_multiplier", "inventory");
            ResourceLocation cargoGood = cargoGood(row, goods, context);
            Inventory inventory = row.has("inventory")
                ? parseInventory(object(row, "inventory", context), context, cargoGood)
                : null;
            result.add(new SaleRule(cargoGood, inventory,
                optionalNumber(row, "price_multiplier", 1.0D, 0.0D,
                    MAX_PRICE_MULTIPLIER, context)));
        }
        return result;
    }

    private static Inventory parseInventory(JsonObject json, String context,
                                            ResourceLocation cargoGood) {
        String nested = context + " inventory for " + cargoGood;
        allowOnly(json, nested, "initial", "capacity", "daily_restock");
        return new Inventory(
            number(json, "initial", 0, 1e15, nested),
            number(json, "capacity", Double.MIN_NORMAL, 1e15, nested),
            number(json, "daily_restock", 0, 1e15, nested));
    }

    private static List<AcquisitionRule> parseAcquisitions(JsonArray rows,
                                                            String context) {
        List<AcquisitionRule> result = new ArrayList<>();
        Set<ResourceLocation> goods = new HashSet<>();
        for (JsonElement element : rows) {
            JsonObject row = row(element, "acquisitions", context);
            allowOnly(row, context, "cargo_good", "price_multiplier",
                "daily_limit");
            ResourceLocation cargoGood = cargoGood(row, goods, context);
            int dailyLimit = row.has("daily_limit")
                ? CargoDataJson.requiredInt(row, "daily_limit", 1,
                    Integer.MAX_VALUE, context) : 0;
            result.add(new AcquisitionRule(cargoGood, dailyLimit,
                optionalNumber(row, "price_multiplier", 1.0D, 0.0D,
                    MAX_PRICE_MULTIPLIER, context)));
        }
        return result;
    }

    private static ResourceLocation cargoGood(JsonObject row,
                                               Set<ResourceLocation> goods,
                                               String context) {
        ResourceLocation id = CargoDataJson.requiredResourceLocation(row,
            "cargo_good", context);
        if (!goods.add(id)) {
            throw new IllegalArgumentException("Duplicate cargo_good " + id
                + " in " + context);
        }
        return id;
    }

    private static JsonObject row(JsonElement element, String side,
                                  String context) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException(side + " entries must be objects in " + context);
        }
        return element.getAsJsonObject();
    }

    private static JsonArray array(JsonObject json, String key, String context) {
        if (!json.has(key) || !json.get(key).isJsonArray()) {
            throw new IllegalArgumentException("Expected array " + key + " in " + context);
        }
        return json.getAsJsonArray(key);
    }

    private static JsonObject object(JsonObject json, String key,
                                     String context) {
        if (!json.has(key) || !json.get(key).isJsonObject()) {
            throw new IllegalArgumentException("Expected object " + key + " in " + context);
        }
        return json.getAsJsonObject(key);
    }

    private static double number(JsonObject json, String key, double min,
                                 double max, String context) {
        return CargoDataJson.requiredDouble(json, key, min, max, context);
    }

    private static double optionalNumber(JsonObject json, String key,
                                         double fallback, double min,
                                         double max, String context) {
        return json.has(key) ? number(json, key, min, max, context) : fallback;
    }

    private static void allowOnly(JsonObject json, String context,
                                  String... fields) {
        Set<String> allowed = Set.of(fields);
        json.keySet().stream().filter(field -> !allowed.contains(field))
            .findFirst().ifPresent(field -> {
                throw new IllegalArgumentException("Unknown field " + field
                    + " in " + context);
            });
    }

    public record Inventory(double initial, double capacity,
                            double dailyRestock) {
        public Inventory {
            if (!Double.isFinite(initial) || initial < 0.0D
                || !Double.isFinite(capacity) || capacity <= 0.0D
                || !Double.isFinite(dailyRestock) || dailyRestock < 0.0D
                || initial > capacity) {
                throw new IllegalArgumentException("Invalid sale inventory");
            }
        }
    }

    public record SaleRule(ResourceLocation cargoGood,
                           @Nullable Inventory inventory,
                           double priceMultiplier) {
        public SaleRule {
            Objects.requireNonNull(cargoGood, "cargoGood");
            validatePriceMultiplier(cargoGood, priceMultiplier);
        }
    }

    public record AcquisitionRule(ResourceLocation cargoGood, int dailyLimit,
                                  double priceMultiplier) {
        public AcquisitionRule {
            Objects.requireNonNull(cargoGood, "cargoGood");
            if (dailyLimit < 0) {
                throw new IllegalArgumentException("Invalid daily limit for " + cargoGood);
            }
            validatePriceMultiplier(cargoGood, priceMultiplier);
        }

        public boolean dailyLimitEnabled() {
            return dailyLimit > 0;
        }
    }

    private static void validatePriceMultiplier(ResourceLocation cargoGood,
                                                double priceMultiplier) {
        if (!Double.isFinite(priceMultiplier) || priceMultiplier < 0.0D
            || priceMultiplier > MAX_PRICE_MULTIPLIER) {
            throw new IllegalArgumentException("Invalid price multiplier for " + cargoGood);
        }
    }
}
