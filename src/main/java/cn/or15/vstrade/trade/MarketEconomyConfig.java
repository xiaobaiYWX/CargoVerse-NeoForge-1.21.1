package cn.or15.vstrade.trade;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record MarketEconomyConfig(
    ResourceLocation id,
    double minModifier,
    double maxModifier,
    double tradeStep,
    double dailyRecoveryStep,
    long ticksPerDay
) {
    public static final MarketEconomyConfig DEFAULT = new MarketEconomyConfig(
        ResourceLocation.fromNamespaceAndPath("create_cargoverse", "economy_config"),
        0.70D,
        1.30D,
        0.03D,
        0.05D,
        24000L
    );

    public static MarketEconomyConfig fromJson(ResourceLocation id, JsonObject json) {
        double minModifier = optionalDouble(json, "min_modifier", DEFAULT.minModifier);
        double maxModifier = optionalDouble(json, "max_modifier", DEFAULT.maxModifier);
        if (maxModifier < minModifier) {
            double swap = minModifier;
            minModifier = maxModifier;
            maxModifier = swap;
        }

        return new MarketEconomyConfig(
            id,
            minModifier,
            maxModifier,
            Math.max(0.0D, optionalDouble(json, "trade_step", DEFAULT.tradeStep)),
            Math.max(0.0D, optionalDouble(json, "daily_recovery_step", DEFAULT.dailyRecoveryStep)),
            Math.max(1L, optionalLong(json, "ticks_per_day", DEFAULT.ticksPerDay))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("minModifier", this.minModifier);
        out.put("maxModifier", this.maxModifier);
        out.put("tradeStep", this.tradeStep);
        out.put("dailyRecoveryStep", this.dailyRecoveryStep);
        out.put("ticksPerDay", this.ticksPerDay);
        return out;
    }

    private static double optionalDouble(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsDouble();
    }

    private static long optionalLong(JsonObject json, String key, long fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsLong();
    }
}


