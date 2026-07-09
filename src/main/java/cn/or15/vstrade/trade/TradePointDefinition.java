package cn.or15.vstrade.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record TradePointDefinition(
    ResourceLocation id,
    String displayName,
    double initialProsperity,
    double initialActivity,
    long targetDailyTradeValue,
    double prosperityGainPerTarget,
    double activityDecayPerInactiveDay,
    double minPriceModifier,
    double maxPriceModifier,
    double tradePriceStep,
    double dailyPriceRecoveryStep,
    long ticksPerDay,
    Map<String, CargoTypeSensitivity> highSensitivityCargoTypes,
    Map<String, CargoTypeSensitivity> lowSensitivityCargoTypes
) {
    public static final double DEFAULT_INITIAL_PROSPERITY = 1.0D;
    public static final double DEFAULT_INITIAL_ACTIVITY = 1.0D;
    public static final long DEFAULT_TARGET_DAILY_TRADE_VALUE = 1000L;
    public static final double DEFAULT_PROSPERITY_GAIN_PER_TARGET = 0.08D;
    public static final double DEFAULT_ACTIVITY_DECAY_PER_INACTIVE_DAY = 0.25D;
    public static final double DEFAULT_MIN_PRICE_MODIFIER = 0.70D;
    public static final double DEFAULT_MAX_PRICE_MODIFIER = 1.30D;
    public static final double DEFAULT_TRADE_PRICE_STEP = 0.03D;
    public static final double DEFAULT_DAILY_PRICE_RECOVERY_STEP = 0.05D;
    public static final long DEFAULT_TICKS_PER_DAY = 24000L;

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
            positiveDouble(json, "initial_prosperity", DEFAULT_INITIAL_PROSPERITY),
            Math.max(0.0D, doubleValue(json, "initial_activity", DEFAULT_INITIAL_ACTIVITY)),
            Math.max(1L, longValue(json, "target_daily_trade_value", DEFAULT_TARGET_DAILY_TRADE_VALUE)),
            Math.max(0.0D, doubleValue(json, "prosperity_gain_per_target", DEFAULT_PROSPERITY_GAIN_PER_TARGET)),
            Math.max(0.0D, doubleValue(json, "activity_decay_per_inactive_day",
                doubleValue(json, "prosperity_decay_per_inactive_day", DEFAULT_ACTIVITY_DECAY_PER_INACTIVE_DAY))),
            minPriceModifier,
            maxPriceModifier,
            Math.max(0.0D, doubleValue(json, "trade_price_step", DEFAULT_TRADE_PRICE_STEP)),
            Math.max(0.0D, doubleValue(json, "daily_price_recovery_step", DEFAULT_DAILY_PRICE_RECOVERY_STEP)),
            Math.max(1L, longValue(json, "ticks_per_day", DEFAULT_TICKS_PER_DAY)),
            sensitivityMap(json, "high_sensitivity_cargo_type", "HighSensitivityCargoType"),
            sensitivityMap(json, "low_sensitivity_cargo_type", "LowSensitivityCargoType")
        );
    }

    public static TradePointDefinition fallback(ResourceLocation id) {
        return new TradePointDefinition(
            id,
            id.toString(),
            DEFAULT_INITIAL_PROSPERITY,
            DEFAULT_INITIAL_ACTIVITY,
            DEFAULT_TARGET_DAILY_TRADE_VALUE,
            DEFAULT_PROSPERITY_GAIN_PER_TARGET,
            DEFAULT_ACTIVITY_DECAY_PER_INACTIVE_DAY,
            DEFAULT_MIN_PRICE_MODIFIER,
            DEFAULT_MAX_PRICE_MODIFIER,
            DEFAULT_TRADE_PRICE_STEP,
            DEFAULT_DAILY_PRICE_RECOVERY_STEP,
            DEFAULT_TICKS_PER_DAY,
            Map.of(),
            Map.of()
        );
    }

    public CargoTypeSensitivity sensitivityFor(String cargoType) {
        String key = safe(cargoType);
        CargoTypeSensitivity high = this.highSensitivityCargoTypes.get(key);
        if (high != null) {
            return high;
        }
        CargoTypeSensitivity low = this.lowSensitivityCargoTypes.get(key);
        return low == null ? CargoTypeSensitivity.DEFAULT : low;
    }

    private static Map<String, CargoTypeSensitivity> sensitivityMap(JsonObject json, String snakeKey, String legacyKey) {
        JsonObject object = object(json, snakeKey);
        if (object == null) {
            object = object(json, legacyKey);
        }
        if (object == null) {
            return Map.of();
        }

        Map<String, CargoTypeSensitivity> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            String cargoType = safe(entry.getKey());
            if (cargoType.isBlank() || entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            out.put(cargoType, CargoTypeSensitivity.fromJson(entry.getValue().getAsJsonObject()));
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

    private static double positiveDouble(JsonObject json, String key, double fallback) {
        return Math.max(0.0001D, doubleValue(json, key, fallback));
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

    public record CargoTypeSensitivity(
        double buyPriceModifier,
        double sellPriceModifier,
        double activityModifier
    ) {
        public static final CargoTypeSensitivity DEFAULT = new CargoTypeSensitivity(1.0D, 1.0D, 1.0D);

        static CargoTypeSensitivity fromJson(JsonObject json) {
            return new CargoTypeSensitivity(
                positiveModifier(json, "buy_price_modifier", DEFAULT.buyPriceModifier),
                positiveModifier(json, "sell_price_modifier", DEFAULT.sellPriceModifier),
                positiveModifier(json, "activity_modifier", DEFAULT.activityModifier)
            );
        }

        private static double positiveModifier(JsonObject json, String key, double fallback) {
            return Math.max(0.0D, doubleValue(json, key, fallback));
        }
    }
}
