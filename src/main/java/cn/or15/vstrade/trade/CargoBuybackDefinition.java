package cn.or15.vstrade.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record CargoBuybackDefinition(ResourceLocation id, List<CargoEntry> cargo) {
    public static CargoBuybackDefinition fromJson(ResourceLocation id, JsonObject json) {
        JsonArray array = json != null && json.has("cargo") && json.get("cargo").isJsonArray()
            ? json.getAsJsonArray("cargo")
            : new JsonArray();
        List<CargoEntry> cargo = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject row = element.getAsJsonObject();
            String cargoDefinitionId = string(row, "cargo_definition");
            if (ResourceLocation.tryParse(cargoDefinitionId) != null) {
                cargo.add(new CargoEntry(
                    cargoDefinitionId,
                    Math.max(1, (int) Math.floor(nonNegativeDouble(row, "weight", 1.0D))),
                    Math.floor(nonNegativeDouble(row, "required_prosperity", 0.0D))
                ));
            }
        }
        return new CargoBuybackDefinition(id, List.copyOf(cargo));
    }

    private static double nonNegativeDouble(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return Math.max(0.0D, json.get(key).getAsDouble());
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static String string(JsonObject json, String key) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return "";
        }
        try {
            return json.get(key).getAsString().trim();
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    public record CargoEntry(String cargoDefinitionId, int weight, double requiredProsperity) {
    }
}
