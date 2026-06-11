package cn.or15.vstrade.connector;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record ConnectorConfig(
    ResourceLocation id,
    int lockRange,
    double powerMultiplier,
    double forceInducedTorqueMultiplier,
    double movementThreshold
) {
    private static final double INTERNAL_TARGET_GAP = -0.20D;
    private static final double INTERNAL_POSITION_DEAD_ZONE = 0.02D;
    private static final double INTERNAL_ANGULAR_DAMPING = 24000.0D;
    private static final double INTERNAL_MAX_FORCE = 140000.0D;
    private static final double INTERNAL_MAX_TORQUE = 22000.0D;

    public static final ConnectorConfig DEFAULT = new ConnectorConfig(
        ResourceLocation.fromNamespaceAndPath("vs_trade", "connector_config"),
        2,
        1.0D,
        0.0D,
        0.2D
    );

    public static ConnectorConfig fromJson(ResourceLocation id, JsonObject json) {
        return new ConnectorConfig(
            id,
            clampInt(optionalInt(json, "lock_range", DEFAULT.lockRange), 1, 16),
            Math.max(0.0D, optionalDouble(json, "power_multiplier", DEFAULT.powerMultiplier)),
            clampDouble(optionalDouble(json, "force_induced_torque_multiplier", DEFAULT.forceInducedTorqueMultiplier), 0.0D, 4.0D),
            clampDouble(optionalDouble(json, "movement_threshold", DEFAULT.movementThreshold), 0.0D, 4.0D)
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("lockRange", this.lockRange);
        out.put("powerMultiplier", this.powerMultiplier);
        out.put("forceInducedTorqueMultiplier", this.forceInducedTorqueMultiplier);
        out.put("movementThreshold", this.movementThreshold);
        out.put("targetGap", targetGap());
        out.put("positionDeadZone", positionDeadZone());
        out.put("angularDamping", angularDamping());
        out.put("maxForce", maxForce());
        out.put("maxTorque", maxTorque());
        return out;
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("lock_range", this.lockRange);
        json.addProperty("power_multiplier", this.powerMultiplier);
        json.addProperty("force_induced_torque_multiplier", this.forceInducedTorqueMultiplier);
        json.addProperty("movement_threshold", this.movementThreshold);
        return json;
    }

    public double targetGap() {
        return INTERNAL_TARGET_GAP;
    }

    public double positionDeadZone() {
        return INTERNAL_POSITION_DEAD_ZONE;
    }

    public double angularDamping() {
        return INTERNAL_ANGULAR_DAMPING;
    }

    public double maxForce() {
        return INTERNAL_MAX_FORCE;
    }

    public double maxTorque() {
        return INTERNAL_MAX_TORQUE;
    }

    private static int optionalInt(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsInt();
    }

    private static double optionalDouble(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsDouble();
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
