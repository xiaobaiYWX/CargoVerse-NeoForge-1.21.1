package cn.or15.vstrade.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

public record TradePointDefinition(
    ResourceLocation id,
    String displayName,
    String nodeRole,
    int initialProsperityLevel,
    double initialProsperityExperience,
    double initialActivity,
    int activityWindowDays,
    int expectedDailyTrades,
    double activityStep,
    int[] upgradeRequirements,
    int[] upgradeListCounts,
    double minPriceModifier,
    double maxPriceModifier,
    double tradePriceStep,
    double dailyPriceRecoveryStep,
    double restockQuantityMin,
    double restockQuantityMax,
    long ticksPerDay,
    Map<String, CargoTypeSensitivity> outputResources,
    Map<String, CargoTypeSensitivity> consumedResources,
    List<ShopDefinitionEntry> shopDefinitions,
    List<CargoSaleDefinition.CargoEntry> saleCargo
) {
    public static final int DEFAULT_INITIAL_PROSPERITY_LEVEL = 0;
    public static final double DEFAULT_INITIAL_PROSPERITY_EXPERIENCE = 0.0D;
    public static final double DEFAULT_INITIAL_ACTIVITY = 1.0D;
    public static final int DEFAULT_ACTIVITY_WINDOW_DAYS = 7;
    public static final int DEFAULT_EXPECTED_DAILY_TRADES = 10;
    public static final double DEFAULT_ACTIVITY_STEP = 0.15D;
    public static final int DEFAULT_INITIAL_LIST_COUNT = 5;
    public static final double DEFAULT_HIGH_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER = 1.25D;
    public static final double DEFAULT_LOW_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER = 0.75D;
    public static final double DEFAULT_MIN_PRICE_MODIFIER = 0.70D;
    public static final double DEFAULT_MAX_PRICE_MODIFIER = 1.30D;
    public static final double DEFAULT_TRADE_PRICE_STEP = 0.03D;
    public static final double DEFAULT_DAILY_PRICE_RECOVERY_STEP = 0.05D;
    public static final long DEFAULT_TICKS_PER_DAY = 24000L;
    private static final int[] DEFAULT_PROSPERITY_REQUIREMENTS = {30, 80, 180, 400, 800};

    public TradePointDefinition {
        upgradeRequirements = upgradeRequirements == null || upgradeRequirements.length == 0
            ? Arrays.copyOf(DEFAULT_PROSPERITY_REQUIREMENTS, DEFAULT_PROSPERITY_REQUIREMENTS.length)
            : Arrays.copyOf(upgradeRequirements, upgradeRequirements.length);
        upgradeListCounts = upgradeListCounts == null || upgradeListCounts.length == 0
            ? new int[]{3, 5, 9, 13, 20, 30}
            : Arrays.copyOf(upgradeListCounts, upgradeListCounts.length);
        outputResources = outputResources == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(outputResources));
        consumedResources = consumedResources == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(consumedResources));
        shopDefinitions = shopDefinitions == null ? List.of() : List.copyOf(shopDefinitions);
        saleCargo = saleCargo == null ? List.of() : List.copyOf(saleCargo);
    }

    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        JsonObject activity = object(json, "activity");
        JsonObject dynamicEconomy = object(json, "dynamic_economy");
        int[] upgradeRequirements = intArray(json, "upgrade_experience", DEFAULT_PROSPERITY_REQUIREMENTS, 1);
        int[] upgradeListCounts = intArray(json, "upgrade_list_count", new int[]{3, 5, 9, 13, 20, 30}, 0);
        JsonObject restockRange = object(activity, "restock_quantity_range");
        double minPriceModifier = doubleValue(dynamicEconomy, "min_price_modifier", DEFAULT_MIN_PRICE_MODIFIER);
        double maxPriceModifier = doubleValue(dynamicEconomy, "max_price_modifier", DEFAULT_MAX_PRICE_MODIFIER);
        if (maxPriceModifier < minPriceModifier) {
            double swap = minPriceModifier;
            minPriceModifier = maxPriceModifier;
            maxPriceModifier = swap;
        }
        return new TradePointDefinition(
            id,
            string(json, "display_name", id.toString()),
            string(json, "node_role", "resource_site"),
            clampInt(intValue(json, "initial_level", DEFAULT_INITIAL_PROSPERITY_LEVEL), 0, upgradeRequirements.length),
            0.0D,
            Math.max(0.0D, doubleValue(activity, "initial_activity", DEFAULT_INITIAL_ACTIVITY)),
            Math.max(1, intValue(activity, "activity_window_days", DEFAULT_ACTIVITY_WINDOW_DAYS)),
            Math.max(1, intValue(activity, "expected_daily_trades", DEFAULT_EXPECTED_DAILY_TRADES)),
            clamp(doubleValue(activity, "activity_step", DEFAULT_ACTIVITY_STEP), 0.0D, 1.0D),
            upgradeRequirements,
            upgradeListCounts,
            minPriceModifier,
            maxPriceModifier,
            Math.max(0.0D, doubleValue(dynamicEconomy, "trade_price_step", DEFAULT_TRADE_PRICE_STEP)),
            Math.max(0.0D, doubleValue(dynamicEconomy, "daily_price_recovery_step", DEFAULT_DAILY_PRICE_RECOVERY_STEP)),
            Math.max(0.0D, doubleValue(restockRange, "min", 0.0D)),
            Math.max(0.0D, doubleValue(restockRange, "max", 1.5D)),
            Math.max(1L, longValue(json, "ticks_per_day", DEFAULT_TICKS_PER_DAY)),
            sensitivityMap(json, "output_resources", true),
            sensitivityMap(json, "consumed_resources", false),
            shopDefinitions(json),
            saleCargo(json)
        );
    }

    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(
            id,
            id.toString(),
            "resource_site",
            DEFAULT_INITIAL_PROSPERITY_LEVEL,
            DEFAULT_INITIAL_PROSPERITY_EXPERIENCE,
            DEFAULT_INITIAL_ACTIVITY,
            DEFAULT_ACTIVITY_WINDOW_DAYS,
            DEFAULT_EXPECTED_DAILY_TRADES,
            DEFAULT_ACTIVITY_STEP,
            DEFAULT_PROSPERITY_REQUIREMENTS,
            new int[]{3, 5, 9, 13, 20, 30},
            DEFAULT_MIN_PRICE_MODIFIER,
            DEFAULT_MAX_PRICE_MODIFIER,
            DEFAULT_TRADE_PRICE_STEP,
            DEFAULT_DAILY_PRICE_RECOVERY_STEP,
            0.0D,
            1.5D,
            DEFAULT_TICKS_PER_DAY,
            Map.of(),
            Map.of(),
            List.of(),
            List.of()
        );
    }

    public int prosperityRequirementForNextLevel(int currentLevel) {
        int index = clampInt(currentLevel, 0, this.upgradeRequirements.length);
        return index >= this.upgradeRequirements.length ? Integer.MAX_VALUE : this.upgradeRequirements[index];
    }

    public int maxProsperityLevel() {
        return this.upgradeRequirements.length;
    }

    public int prosperityRequirementSumToLevel(int level) {
        int safeLevel = clampInt(level, 0, this.upgradeRequirements.length);
        return Arrays.stream(this.upgradeRequirements, 0, safeLevel).sum();
    }

    public int listCountForLevel(int level) {
        int index = clampInt(level, 0, this.upgradeListCounts.length - 1);
        return Math.max(0, this.upgradeListCounts[index]);
    }

    public int maximumListCount() {
        return Arrays.stream(this.upgradeListCounts).max().orElse(0);
    }

    public CargoTypeSensitivity sensitivityFor(String cargoType) {
        String key = CargoType.normalize(cargoType);
        CargoTypeSensitivity output = this.outputResources.get(key);
        if (output != null) {
            return output;
        }
        CargoTypeSensitivity consumed = this.consumedResources.get(key);
        return consumed == null ? CargoTypeSensitivity.DEFAULT : consumed;
    }

    public String selectShopDefinition(long seed) {
        if (this.shopDefinitions.isEmpty()) {
            return "";
        }
        long totalWeight = 0L;
        for (ShopDefinitionEntry entry : this.shopDefinitions) {
            totalWeight = totalWeight > Long.MAX_VALUE - entry.weight()
                ? Long.MAX_VALUE
                : totalWeight + entry.weight();
        }
        long roll = Math.floorMod(mix64(seed), Math.max(1L, totalWeight));
        for (ShopDefinitionEntry entry : this.shopDefinitions) {
            roll -= entry.weight();
            if (roll < 0L) {
                return entry.id();
            }
        }
        return this.shopDefinitions.getLast().id();
    }

    private static List<ShopDefinitionEntry> shopDefinitions(JsonObject json) {
        JsonArray array = array(json, "shop_definitions");
        if (array == null) return List.of();
        List<ShopDefinitionEntry> out = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) continue;
            JsonObject row = element.getAsJsonObject();
            String id = string(row, "id", "");
            if (ResourceLocation.tryParse(id) == null) continue;
            out.add(new ShopDefinitionEntry(id, Math.max(1, intValue(row, "weight", 1))));
        }
        return List.copyOf(out);
    }

    private static long mix64(long value) {
        long mixed = value;
        mixed = (mixed ^ (mixed >>> 30)) * 0xbf58476d1ce4e5b9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94d049bb133111ebL;
        return mixed ^ (mixed >>> 31);
    }

    private static List<CargoSaleDefinition.CargoEntry> saleCargo(JsonObject json) {
        JsonObject section = object(json, "cargo_sale");
        JsonArray array = array(section, "cargo");
        if (array == null) return List.of();
        List<CargoSaleDefinition.CargoEntry> out = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) continue;
            JsonObject row = element.getAsJsonObject();
            String id = string(row, "cargo_definition", "");
            if (ResourceLocation.tryParse(id) == null) continue;
            out.add(new CargoSaleDefinition.CargoEntry(
                id,
                Math.max(1, intValue(row, "weight", 1)),
                boolValue(row, "always_available", false),
                Math.max(0, intValue(row, "required_prosperity", 0))
            ));
        }
        return List.copyOf(out);
    }

    private static Map<String, CargoTypeSensitivity> sensitivityMap(JsonObject json, String key, boolean output) {
        JsonObject object = object(json, key);
        if (object == null) {
            return Map.of();
        }

        Map<String, CargoTypeSensitivity> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            String cargoType = CargoType.normalize(entry.getKey());
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            out.put(cargoType, CargoTypeSensitivity.fromJson(entry.getValue().getAsJsonObject(), output));
        }
        return Map.copyOf(out);
    }

    private static int[] intArray(JsonObject json, String key, int[] fallback, int min) {
        JsonArray values = array(json, key);
        if (values == null || values.isEmpty()) return Arrays.copyOf(fallback, fallback.length);
        int[] out = new int[values.size()];
        for (int i = 0; i < values.size(); i++) {
            try {
                out[i] = Math.max(min, values.get(i).getAsInt());
            } catch (RuntimeException ignored) {
                out[i] = fallback[Math.min(i, fallback.length - 1)];
            }
        }
        return out;
    }

    private static JsonArray array(JsonObject json, String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonArray()) {
            return null;
        }
        return json.getAsJsonArray(key);
    }

    private static JsonObject object(JsonObject json, String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonObject()) {
            return null;
        }
        return json.getAsJsonObject(key);
    }

    private static String string(JsonObject json, String key, String fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            String value = json.get(key).getAsString();
            return value == null ? fallback : value.trim();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static double doubleValue(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsDouble();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int intValue(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsInt();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static long longValue(JsonObject json, String key, long fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsLong();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static boolean boolValue(JsonObject json, String key, boolean fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        try {
            return json.get(key).getAsBoolean();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public record CargoTypeSensitivity(
        double buyPriceModifier,
        double sellPriceModifier,
        double prosperityExperienceModifier,
        int requiredProsperity,
        int naturalCargoUnitsIncrease,
        int stockMax,
        Production production,
        Inventory inventory
    ) {
        public static final CargoTypeSensitivity DEFAULT = new CargoTypeSensitivity(1.0D, 1.0D, 1.0D, 0, 0, 500, Production.DISABLED, Inventory.DISABLED);

        static CargoTypeSensitivity fromJson(JsonObject json, boolean output) {
            return new CargoTypeSensitivity(
                output ? 1.0D : positiveModifier(json, "buy_price_modifier", 1.0D),
                output ? positiveModifier(json, "sell_price_modifier", 1.0D) : 1.0D,
                output ? 0.0D : positiveModifier(json, "prosperity_experience_modifier", 1.0D),
                Math.max(0, intValue(json, "required_prosperity", 0)),
                output ? Math.max(0, intValue(json, "natural_cargo_units_increase", 10)) : 0,
                output ? Math.max(1, intValue(json, "stock_max", 500)) : 500,
                output ? Production.fromJson(object(json, "production")) : Production.DISABLED,
                output ? Inventory.DISABLED : Inventory.fromJson(object(json, "inventory"))
            );
        }

        private static double positiveModifier(JsonObject json, String key, double fallback) {
            return Math.max(0.0D, doubleValue(json, key, fallback));
        }
    }

    public record Production(boolean enabled, Map<String, Integer> inputs, int outputCargoUnits) {
        public static final Production DISABLED = new Production(false, Map.of(), 10);

        static Production fromJson(JsonObject json) {
            if (json == null) return DISABLED;
            Map<String, Integer> inputs = new LinkedHashMap<>();
            JsonObject inputObject = object(json, "inputs");
            if (inputObject != null) {
                for (Map.Entry<String, JsonElement> entry : inputObject.entrySet()) {
                    try {
                        int amount = Math.max(0, entry.getValue().getAsInt());
                        if (amount > 0) inputs.put(CargoType.normalize(entry.getKey()), amount);
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            return new Production(
                boolValue(json, "enabled", false),
                Map.copyOf(inputs),
                Math.max(1, intValue(json, "output_cargo_units", 10))
            );
        }
    }

    public record Inventory(boolean enabled, int initial, int max) {
        public static final Inventory DISABLED = new Inventory(false, 0, 500);

        static Inventory fromJson(JsonObject json) {
            if (json == null) return DISABLED;
            int max = Math.max(0, intValue(json, "max", 500));
            return new Inventory(boolValue(json, "enabled", false), clampInt(intValue(json, "initial", 0), 0, max), max);
        }
    }

    public record ShopDefinitionEntry(String id, int weight) {
        public ShopDefinitionEntry {
            id = id == null ? "" : id.trim();
            weight = Math.max(1, weight);
        }
    }
}
