package cn.or15.cargoverse.trade;

import com.google.gson.JsonObject;

public record ShippingStatsConfig(
    double shippingCountK,
    double earnedAmountK,
    double carrierTimeKSeconds,
    double totalWeightK,
    double integrityScoreStep
) {
    public static final ShippingStatsConfig DEFAULT = new ShippingStatsConfig(
        50.0D,
        5000.0D,
        60.0D * 60.0D * 6.0D,
        500.0D,
        0.1D
    );

    public static ShippingStatsConfig fromJson(JsonObject json) {
        if (json == null) {
            return DEFAULT;
        }
        return new ShippingStatsConfig(
            positive(json, "shipping_count_k", DEFAULT.shippingCountK),
            positive(json, "earned_amount_k", DEFAULT.earnedAmountK),
            positive(json, "carrier_time_k_seconds", DEFAULT.carrierTimeKSeconds),
            positive(json, "total_weight_k", DEFAULT.totalWeightK),
            range(json, "integrity_score_step", DEFAULT.integrityScoreStep, 0.001D, 1.0D)
        );
    }

    public double carrierTimeKTicks() {
        return this.carrierTimeKSeconds * 20.0D;
    }

    private static double positive(JsonObject json, String key, double fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            double value = json.get(key).getAsDouble();
            return value > 0.0D ? value : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static double range(JsonObject json, String key, double fallback, double min, double max) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            double value = json.get(key).getAsDouble();
            if (value < min || value > max) {
                return fallback;
            }
            return value;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}
