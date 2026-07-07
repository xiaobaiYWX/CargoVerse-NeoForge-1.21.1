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
    double prosperityDecayPerInactiveDay,
    Map<String, CargoTypeSensitivity> highSensitivityCargoTypes,
    Map<String, CargoTypeSensitivity> lowSensitivityCargoTypes
) {
    public static final double DEFAULT_INITIAL_PROSPERITY = 1.0D;
    public static final double DEFAULT_INITIAL_ACTIVITY = 0.0D;
    public static final long DEFAULT_TARGET_DAILY_TRADE_VALUE = 1000L;
    public static final double DEFAULT_PROSPERITY_GAIN_PER_TARGET = 0.08D;
    public static final double DEFAULT_PROSPERITY_DECAY_PER_INACTIVE_DAY = 0.03D;

    public static TradePointDefinition fromJson(ResourceLocation id, JsonObject json) {
        return new TradePointDefinition(
            id,
            string(json, "display_name", id.toString()),
            positiveDouble(json, "initial_prosperity", DEFAULT_INITIAL_PROSPERITY),
            Math.max(0.0D, doubleValue(json, "initial_activity", DEFAULT_INITIAL_ACTIVITY)),
            Math.max(1L, longValue(json, "target_daily_trade_value", DEFAULT_TARGET_DAILY_TRADE_VALUE)),
            Math.max(0.0D, doubleValue(json, "prosperity_gain_per_target", DEFAULT_PROSPERITY_GAIN_PER_TARGET)),
            Math.max(0.0D, doubleValue(json, "prosperity_decay_per_inactive_day", DEFAULT_PROSPERITY_DECAY_PER_INACTIVE_DAY)),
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
            DEFAULT_PROSPERITY_DECAY_PER_INACTIVE_DAY,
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
