package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/** Converts validated cargo affix specs into the normalized runtime representation. */
public final class CargoAffixDefinitionParser {
    private CargoAffixDefinitionParser() {}

    public static CargoAffixDefinition parse(ResourceLocation ownerId, CargoAffixSpec spec) {
        ResourceLocation affixId = spec.id();
        String id = affixId.getPath();
        JsonObject json = spec.parameters();
        JsonObject params = new JsonObject();
        switch (id) {
            case "time_limit" -> params.addProperty("time_limit_ticks",
                Math.max(20, optionalInt(json, "time_tick", optionalInt(json, "time_limit_ticks", 24000))));
            case "moisture_proof", "cold_proof", "cold_chain" -> params.addProperty("damage_per_second",
                Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            case "keep_upright" -> {
                params.addProperty("damage_per_second", Math.max(0.0D,
                    optionalDouble(json, "damage_per_second", 1.0D)));
                params.addProperty("min_up_dot", Math.max(-1.0D,
                    Math.min(1.0D, optionalDouble(json, "min_up_dot", 0.5D))));
            }
            case "fragile" -> {
                params.addProperty("speed_delta_threshold", Math.max(0.0D,
                    optionalDouble(json, "speed_delta_threshold", optionalDouble(json, "delta_threshold", 3.0D))));
                params.addProperty("damage_amount", Math.max(0.0D,
                    optionalDouble(json, "damage_amount", 5.0D)));
            }
            case "height_limit" -> {
                params.addProperty("height_threshold", optionalDouble(json, "height_threshold", 256.0D));
                params.addProperty("damage_per_second", Math.max(0.0D,
                    optionalDouble(json, "damage_per_second", 1.0D)));
            }
            case "light_sensitive" -> {
                params.addProperty("light_threshold", Math.max(0,
                    Math.min(15, optionalInt(json, "light_threshold", 7))));
                params.addProperty("damage_per_second", Math.max(0.0D,
                    optionalDouble(json, "damage_per_second", 1.0D)));
            }
            case "radioactive" -> {
                params.addProperty("radius", Math.max(2.0D,
                    Math.min(16.0D, optionalDouble(json, "radius", 2.0D))));
                params.addProperty("effect_duration_ticks", Math.max(20,
                    Math.min(12000, optionalInt(json, "effect_duration_ticks", 120))));
                params.addProperty("effect_amplifier", Math.max(0,
                    Math.min(255, optionalInt(json, "effect_amplifier", 0))));
                JsonArray effectIds = new JsonArray();
                JsonArray configured = json.has("effect_ids") && json.get("effect_ids").isJsonArray()
                    ? json.getAsJsonArray("effect_ids") : null;
                if (configured != null) {
                    for (JsonElement element : configured) {
                        if (effectIds.size() >= 16) break;
                        if (element != null && element.isJsonPrimitive()) {
                            String effectId = element.getAsString().trim();
                            if (ResourceLocation.tryParse(effectId) != null) effectIds.add(effectId);
                        }
                    }
                }
                params.add("effect_ids", effectIds);
            }
            case "flammable" -> {
                params.addProperty("ignition_temperature", range(
                    optionalDouble(json, "ignition_temperature", 100.0D), 0.001D, 1_000_000.0D));
                params.addProperty("sunlight_threshold", Math.max(0,
                    Math.min(15, optionalInt(json, "sunlight_threshold", 12))));
                params.addProperty("sunlight_heat_per_second", range(
                    optionalDouble(json, "sunlight_heat_per_second", 1.0D), 0.0D, 100_000.0D));
                params.addProperty("hot_biome_temperature_threshold", range(
                    optionalDouble(json, "hot_biome_temperature_threshold", 1.5D), -10.0D, 10.0D));
                params.addProperty("hot_biome_heat_per_second", range(
                    optionalDouble(json, "hot_biome_heat_per_second", 1.0D), 0.0D, 100_000.0D));
                params.addProperty("cold_biome_temperature_threshold", range(
                    optionalDouble(json, "cold_biome_temperature_threshold", 0.15D), -10.0D, 10.0D));
                params.addProperty("cold_biome_cooling_per_second", range(
                    optionalDouble(json, "cold_biome_cooling_per_second", 1.0D), 0.0D, 100_000.0D));
                params.addProperty("shade_cooling_per_second", range(
                    optionalDouble(json, "shade_cooling_per_second", 0.5D), 0.0D, 100_000.0D));
                params.addProperty("burning_damage_per_second", range(
                    optionalDouble(json, "burning_damage_per_second", 2.0D), 0.0D, 100_000.0D));
            }
            default -> throw new IllegalArgumentException("Unsupported cargo affix " + affixId
                + " referenced by " + ownerId);
        }
        return new CargoAffixDefinition(
            affixId,
            "affix.cargoverse." + id + ".name",
            "affix.cargoverse." + id + ".description",
            id,
            params
        );
    }

    private static int optionalInt(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        return json.get(key).getAsInt();
    }

    private static double optionalDouble(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        return json.get(key).getAsDouble();
    }

    private static double range(double value, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
    }
}
