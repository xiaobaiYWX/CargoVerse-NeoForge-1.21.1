package cn.or15.vstrade.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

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
    double supplyGrowthMultiplier,
    double supplyDailyDecay,
    int extraDisplayCount,
    double maxStockBonus,
    double minPriceModifier,
    double maxPriceModifier,
    double tradePriceStep,
    double dailyPriceRecoveryStep,
    long ticksPerDay,
    Map<String, CargoTypeSensitivity> highSensitivityCargoTypes,
    Map<String, CargoTypeSensitivity> lowSensitivityCargoTypes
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
    public static final int DEFAULT_EXTRA_DISPLAY_COUNT = 5;
    public static final double DEFAULT_MAX_STOCK_BONUS = 1.0D;
    public static final double DEFAULT_HIGH_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER = 1.25D;
    public static final double DEFAULT_LOW_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER = 0.75D;
    public static final double DEFAULT_MIN_PRICE_MODIFIER = 0.70D;
    public static final double DEFAULT_MAX_PRICE_MODIFIER = 1.30D;
    public static final double DEFAULT_TRADE_PRICE_STEP = 0.03D;
    public static final double DEFAULT_DAILY_PRICE_RECOVERY_STEP = 0.05D;
    public static final long DEFAULT_TICKS_PER_DAY = 24000L;
    private static final int MAX_PROSPERITY_LEVEL = 5;
    private static final int[] DEFAULT_PROSPERITY_REQUIREMENTS = {30, 80, 180, 400, 800};

    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        double minPriceModifier = doubleValue(json, "min_price_modifier", DEFAULT_MIN_PRICE_MODIFIER);
        double maxPriceModifier = doubleValue(json, "max_price_modifier", DEFAULT_MAX_PRICE_MODIFIER);
        if (maxPriceModifier < minPriceModifier) {
            double swap = minPriceModifier;
            minPriceModifier = maxPriceModifier;
            maxPriceModifier = swap;
        }
        return new TradePointDefinition(
            id,
            string(json, "display_name", id.toString()),
            clampInt(intValue(json, "initial_prosperity_level", (int) Math.floor(doubleValue(json, "initial_prosperity", DEFAULT_INITIAL_PROSPERITY_LEVEL))), 0, MAX_PROSPERITY_LEVEL),
            Math.max(0.0D, doubleValue(json, "initial_prosperity_experience", DEFAULT_INITIAL_PROSPERITY_EXPERIENCE)),
            Math.max(0.0D, doubleValue(json, "initial_activity", DEFAULT_INITIAL_ACTIVITY)),
            Math.max(1, intValue(json, "activity_window_days", DEFAULT_ACTIVITY_WINDOW_DAYS)),
            Math.max(1, intValue(json, "expected_daily_trades", DEFAULT_EXPECTED_DAILY_TRADES)),
            clamp(doubleValue(json, "activity_step", DEFAULT_ACTIVITY_STEP), 0.0D, 1.0D),
            clamp(doubleValue(json, "restock_min_multiplier", DEFAULT_RESTOCK_MIN_MULTIPLIER), 0.0D, 1.0D),
            Math.max(1, intValue(json, "initial_restock_time", DEFAULT_INITIAL_RESTOCK_TIME)),
            Math.max(1, intValue(json, "initial_list_count", DEFAULT_INITIAL_LIST_COUNT)),
            Math.max(0.0D, doubleValue(json, "supply_growth_multiplier", DEFAULT_SUPPLY_GROWTH_MULTIPLIER)),
            clamp(doubleValue(json, "supply_daily_decay", DEFAULT_SUPPLY_DAILY_DECAY), 0.0D, 1.0D),
            Math.max(0, intValue(json, "extra_display_count", DEFAULT_EXTRA_DISPLAY_COUNT)),
            Math.max(0.0D, doubleValue(json, "max_stock_bonus", DEFAULT_MAX_STOCK_BONUS)),
            minPriceModifier,
            maxPriceModifier,
            Math.max(0.0D, doubleValue(json, "trade_price_step", DEFAULT_TRADE_PRICE_STEP)),
            Math.max(0.0D, doubleValue(json, "daily_price_recovery_step", DEFAULT_DAILY_PRICE_RECOVERY_STEP)),
            Math.max(1L, longValue(json, "ticks_per_day", DEFAULT_TICKS_PER_DAY)),
            sensitivityMap(json, "high_sensitivity_cargo_type", "HighSensitivityCargoType", DEFAULT_HIGH_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER),
            sensitivityMap(json, "low_sensitivity_cargo_type", "LowSensitivityCargoType", DEFAULT_LOW_SENSITIVITY_PROSPERITY_EXPERIENCE_MODIFIER)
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
            DEFAULT_SUPPLY_GROWTH_MULTIPLIER,
            DEFAULT_SUPPLY_DAILY_DECAY,
            DEFAULT_EXTRA_DISPLAY_COUNT,
            DEFAULT_MAX_STOCK_BONUS,
            DEFAULT_MIN_PRICE_MODIFIER,
            DEFAULT_MAX_PRICE_MODIFIER,
            DEFAULT_TRADE_PRICE_STEP,
            DEFAULT_DAILY_PRICE_RECOVERY_STEP,
            DEFAULT_TICKS_PER_DAY,
            Map.of(),
            Map.of()
        );
    }

    public int prosperityRequirementForNextLevel(int currentLevel) {
        int index = clampInt(currentLevel, 0, MAX_PROSPERITY_LEVEL) ;
        return index >= DEFAULT_PROSPERITY_REQUIREMENTS.length ? Integer.MAX_VALUE : DEFAULT_PROSPERITY_REQUIREMENTS[index];
    }

    public int maxProsperityLevel() {
        return MAX_PROSPERITY_LEVEL;
    }

    public int prosperityRequirementSumToLevel(int level) {
        int safeLevel = clampInt(level, 0, MAX_PROSPERITY_LEVEL);
        return Arrays.stream(DEFAULT_PROSPERITY_REQUIREMENTS, 0, safeLevel).sum();
    }

    public CargoTypeSensitivity sensitivityFor(String cargoType) {
        String key = CargoType.normalize(cargoType);
        CargoTypeSensitivity high = this.highSensitivityCargoTypes.get(key);
        if (high != null) {
            return high;
        }
        CargoTypeSensitivity low = this.lowSensitivityCargoTypes.get(key);
        return low == null ? CargoTypeSensitivity.DEFAULT : low;
    }

    private static Map<String, CargoTypeSensitivity> sensitivityMap(JsonObject json, String snakeKey, String legacyKey, double defaultProsperityExperienceModifier) {
        JsonObject object = object(json, snakeKey);
        if (object == null) {
            object = object(json, legacyKey);
        }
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

    private static String safe(String value) {
        return value == null ? "" : value.trim();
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
        double activityModifier,
        double prosperityExperienceModifier,
        double supplyModifier
    ) {
        public static final CargoTypeSensitivity DEFAULT = new CargoTypeSensitivity(1.0D, 1.0D, 1.0D, 1.0D, 1.0D);

        static CargoTypeSensitivity fromJson(JsonObject json, double defaultProsperityExperienceModifier) {
            return new CargoTypeSensitivity(
                positiveModifier(json, "buy_price_modifier", DEFAULT.buyPriceModifier),
                positiveModifier(json, "sell_price_modifier", DEFAULT.sellPriceModifier),
                positiveModifier(json, "activity_modifier", DEFAULT.activityModifier),
                positiveModifier(json, "prosperity_experience_modifier", defaultProsperityExperienceModifier),
                positiveModifier(json, "supply_modifier", DEFAULT.supplyModifier)
            );
        }

        private static double positiveModifier(JsonObject json, String key, double fallback) {
            return Math.max(0.0D, doubleValue(json, key, fallback));
        }
    }
}
