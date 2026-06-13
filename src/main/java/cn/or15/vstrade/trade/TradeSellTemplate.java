package cn.or15.vstrade.trade;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record TradeSellTemplate(
    ResourceLocation id,
    Map<String, Double> preferredCargoTypes
) {
    public static TradeSellTemplate fromJson(ResourceLocation id, JsonObject json) {
        return new TradeSellTemplate(
            id,
            parseCargoTypeMultipliers(json)
        );
    }

    public double multiplierFor(String cargoType) {
        String key = cargoType == null ? "" : cargoType.trim();
        return key.isBlank() ? 1.0D : Math.max(0.0D, this.preferredCargoTypes.getOrDefault(key, 1.0D));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("preferredCargoTypes", new LinkedHashMap<>(this.preferredCargoTypes));
        return out;
    }

    private static Map<String, Double> parseCargoTypeMultipliers(JsonObject json) {
        Map<String, Double> out = new LinkedHashMap<>();
        JsonObject multipliers = object(json, "preferred_cargo_types");
        if (multipliers == null) {
            multipliers = object(json, "cargo_type_multipliers");
        }
        if (multipliers == null) {
            return out;
        }

        for (Map.Entry<String, JsonElement> entry : multipliers.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonPrimitive()) {
                continue;
            }
            String cargoType = entry.getKey() == null ? "" : entry.getKey().trim();
            if (!cargoType.isBlank()) {
                out.put(cargoType, Math.max(0.0D, entry.getValue().getAsDouble()));
            }
        }
        return out;
    }

    private static JsonObject object(JsonObject json, String key) {
        return json != null && json.has(key) && json.get(key).isJsonObject() ? json.getAsJsonObject(key) : null;
    }
}
