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

public record TradePointDefinition(
    ResourceLocation id,
    String displayName,
    int initialProsperityLevel,
    double initialProsperityExperience,
    double initialActivity,
    int activityWindowDays,
    int expectedDailyTrades,
    double activityStep,
    double restockMinMultiplier,
    int initialRestockTime,
    int initialListCount,
    int[] upgradeRequirements,
    Map<String, CargoSupply> supplyCargoTypes,
    double minPriceModifier,
    double maxPriceModifier,
    double tradePriceStep,
    double dailyPriceRecoveryStep,
    long ticksPerDay,
    Map<String, CargoTypeSensitivity> outputResources,
    Map<String, CargoTypeSensitivity> consumedResources,
    List<CargoSaleDefinition.CargoEntry> saleCargo,
    List<CargoBuybackDefinition.CargoEntry> buybackCargo
) {
    public static final int DEFAULT_INITIAL_PROSPERITY_LEVEL = 0;
    public static final double DEFAULT_INITIAL_PROSPERITY_EXPERIENCE = 0.0D;
    public static final double DEFAULT_INITIAL_ACTIVITY = 1.0D;
    public static final int DEFAULT_ACTIVITY_WINDOW_DAYS = 7;
    public static final int DEFAULT_EXPECTED_DAILY_TRADES = 10;
    public static final double DEFAULT_ACTIVITY_STEP = 0.15D;
    public static final double DEFAULT_RESTOCK_MIN_MULTIPLIER = 0.4D;
    public static final int DEFAULT_INITIAL_RESTOCK_TIME = 24000;
    public static final int DEFAULT_INITIAL_LIST_COUNT = 5;
    public static final double DEFAULT_SUPPLY_GROWTH_MULTIPLIER = 1.0D;
    public static final double DEFAULT_SUPPLY_DAILY_DECAY = 0.05D;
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
        supplyCargoTypes = supplyCargoTypes == null ? Map.of() : Map.copyOf(supplyCargoTypes);
        outputResources = outputResources == null ? Map.of() : Map.copyOf(outputResources);
        consumedResources = consumedResources == null ? Map.of() : Map.copyOf(consumedResources);
        saleCargo = saleCargo == null ? List.of() : List.copyOf(saleCargo);
        buybackCargo = buybackCargo == null ? List.of() : List.copyOf(buybackCargo);
    }

    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        JsonObject prosperity = object(json, "prosperity");
        JsonObject activity = object(json, "activity");
        JsonObject cargoSupply = object(json, "cargo_supply");
        JsonObject dynamicEconomy = object(json, "dynamic_economy");
        int[] upgradeRequirements = upgradeRequirements(prosperity);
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
            clampInt(intValue(prosperity, "initial_level", DEFAULT_INITIAL_PROSPERITY_LEVEL), 0, upgradeRequirements.length),
            Math.max(0.0D, doubleValue(prosperity, "initial_experience", DEFAULT_INITIAL_PROSPERITY_EXPERIENCE)),
            Math.max(0.0D, doubleValue(activity, "initial_activity", DEFAULT_INITIAL_ACTIVITY)),
            Math.max(1, intValue(activity, "activity_window_days", DEFAULT_ACTIVITY_WINDOW_DAYS)),
            Math.max(1, intValue(activity, "expected_daily_trades", DEFAULT_EXPECTED_DAILY_TRADES)),
            clamp(doubleValue(activity, "activity_step", DEFAULT_ACTIVITY_STEP), 0.0D, 1.0D),
            clamp(doubleValue(activity, "restock_min_multiplier", DEFAULT_RESTOCK_MIN_MULTIPLIER), 0.0D, 1.0D),
            Math.max(1, intValue(activity, "initial_restock_time", DEFAULT_INITIAL_RESTOCK_TIME)),
            Math.max(1, intValue(cargoSupply, "initial_list_count", DEFAULT_INITIAL_LIST_COUNT)),
            upgradeRequirements,
            supplyCargoTypes(cargoSupply),
            minPriceModifier,
            maxPriceModifier,
            Math.max(0.0D, doubleValue(dynamicEconomy, "trade_price_step", DEFAULT_TRADE_PRICE_STEP)),
            Math.max(0.0D, doubleValue(dynamicEconomy, "daily_price_recovery_step", DEFAULT_DAILY_PRICE_RECOVERY_STEP)),
            Math.max(1L, longValue(json, "ticks_per_day", DEFAULT_TICKS_PER_DAY)),
            sensitivityMap(json, "output_resources", DEFAULT_HIGH_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER),
            sensitivityMap(json, "consumed_resources", DEFAULT_LOW_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER),
            saleCargo(json),
            buybackCargo(json)
        );
    }

    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(
            id,
            id.toString(),
            DEFAULT_INITIAL_PROSPERITY_LEVEL,
            DEFAULT_INITIAL_PROSPERITY_EXPERIENCE,
            DEFAULT_INITIAL_ACTIVITY,
            DEFAULT_ACTIVITY_WINDOW_DAYS,
            DEFAULT_EXPECTED_DAILY_TRADES,
            DEFAULT_ACTIVITY_STEP,
            DEFAULT_RESTOCK_MIN_MULTIPLIER,
            DEFAULT_INITIAL_RESTOCK_TIME,
            DEFAULT_INITIAL_LIST_COUNT,
            DEFAULT_PROSPERITY_REQUIREMENTS,
            Map.of(),
            DEFAULT_MIN_PRICE_MODIFIER,
            DEFAULT_MAX_PRICE_MODIFIER,
            DEFAULT_TRADE_PRICE_STEP,
            DEFAULT_DAILY_PRICE_RECOVERY_STEP,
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

    public CargoTypeSensitivity sensitivityFor(String cargoType) {
        String key = CargoType.normalize(cargoType);
        CargoTypeSensitivity output = this.outputResources.get(key);
        if (output != null) {
            return output;
        }
        CargoTypeSensitivity consumed = this.consumedResources.get(key);
        return consumed == null ? CargoTypeSensitivity.DEFAULT : consumed;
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
                Math.max(0, intValue(row, "stock", 0)),
                Math.floor(Math.max(0.0D, doubleValue(row, "required_prosperity", 0.0D)))
            ));
        }
        return List.copyOf(out);
    }

    private static List<CargoBuybackDefinition.CargoEntry> buybackCargo(JsonObject json) {
        JsonObject section = object(json, "cargo_buyback");
        JsonArray array = array(section, "cargo");
        if (array == null) return List.of();
        List<CargoBuybackDefinition.CargoEntry> out = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) continue;
            JsonObject row = element.getAsJsonObject();
            String id = string(row, "cargo_definition", "");
            if (ResourceLocation.tryParse(id) == null) continue;
            out.add(new CargoBuybackDefinition.CargoEntry(
                id,
                Math.max(1, intValue(row, "weight", 1)),
                Math.floor(Math.max(0.0D, doubleValue(row, "required_prosperity", 0.0D)))
            ));
        }
        return List.copyOf(out);
    }

    private static Map<String, CargoTypeSensitivity> sensitivityMap(JsonObject json, String key, double defaultProsperityExperienceModifier) {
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
            out.put(cargoType, CargoTypeSensitivity.fromJson(entry.getValue().getAsJsonObject(), defaultProsperityExperienceModifier));
        }
        return Map.copyOf(out);
    }

    private static Map<String, CargoSupply> supplyCargoTypes(JsonObject cargoSupply) {
        JsonObject object = object(cargoSupply, "supply_cargo_type");
        if (object == null) {
            return Map.of();
        }

        Map<String, CargoSupply> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            String cargoType = CargoType.normalize(entry.getKey());
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            out.put(cargoType, CargoSupply.fromJson(entry.getValue().getAsJsonObject()));
        }
        return Map.copyOf(out);
    }

    private static int[] upgradeRequirements(JsonObject prosperity) {
        JsonArray array = array(prosperity, "upgrade_experience");
        if (array == null || array.isEmpty()) {
            return Arrays.copyOf(DEFAULT_PROSPERITY_REQUIREMENTS, DEFAULT_PROSPERITY_REQUIREMENTS.length);
        }
        int[] out = new int[array.size()];
        for (int i = 0; i < array.size(); i++) {
            try {
                out[i] = Math.max(1, array.get(i).getAsInt());
            } catch (RuntimeException ignored) {
                out[i] = DEFAULT_PROSPERITY_REQUIREMENTS[Math.min(i, DEFAULT_PROSPERITY_REQUIREMENTS.length - 1)];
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

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public record CargoSupply(
        double supplyGrowthMultiplier,
        double supplyDailyDecay
    ) {
        public static final CargoSupply DEFAULT = new CargoSupply(DEFAULT_SUPPLY_GROWTH_MULTIPLIER, DEFAULT_SUPPLY_DAILY_DECAY);

        static CargoSupply fromJson(JsonObject json) {
            return new CargoSupply(
                Math.max(0.0D, doubleValue(json, "supply_growth_multiplier", DEFAULT.supplyGrowthMultiplier)),
                clamp(doubleValue(json, "supply_daily_decay", DEFAULT.supplyDailyDecay), 0.0D, 1.0D)
            );
        }
    }

    public record CargoTypeSensitivity(
        double buyPriceModifier,
        double sellPriceModifier,
        double prosperityExperienceModifier
    ) {
        public static final CargoTypeSensitivity DEFAULT = new CargoTypeSensitivity(1.0D, 1.0D, 1.0D);

        static CargoTypeSensitivity fromJson(JsonObject json, double defaultProsperityExperienceModifier) {
            return new CargoTypeSensitivity(
                positiveModifier(json, "buy_price_modifier", DEFAULT.buyPriceModifier),
                positiveModifier(json, "sell_price_modifier", DEFAULT.sellPriceModifier),
                positiveModifier(json, "prosperity_experience_modifier", defaultProsperityExperienceModifier)
            );
        }

        private static double positiveModifier(JsonObject json, String key, double fallback) {
            return Math.max(0.0D, doubleValue(json, key, fallback));
        }
    }
}
