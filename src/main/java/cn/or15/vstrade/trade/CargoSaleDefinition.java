package cn.or15.vstrade.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record CargoSaleDefinition(ResourceLocation id, List<CargoEntry> cargo) {
    public static CargoSaleDefinition fromJson(ResourceLocation id, JsonObject json) {
        return new CargoSaleDefinition(
            id,
            entries(json)
        );
    }

    private static List<CargoEntry> entries(JsonObject json) {
        JsonArray array = json != null && json.has("cargo") && json.get("cargo").isJsonArray()
            ? json.getAsJsonArray("cargo")
            : new JsonArray();
        List<CargoEntry> out = new ArrayList<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject row = element.getAsJsonObject();
            String cargoDefinitionId = string(row, "cargo_definition");
            if (ResourceLocation.tryParse(cargoDefinitionId) != null) {
                out.add(new CargoEntry(
                    cargoDefinitionId,
                    integer(row, "weight", 1, 1, Integer.MAX_VALUE),
                    bool(row, "always_available", false),
                    integer(row, "stock_max", 15, 1, 15),
                    (int) Math.floor(nonNegativeDouble(row, "required_prosperity", 0.0D))
                ));
            }
        }
        return List.copyOf(out);
    }

    private static int integer(JsonObject json, String key, int fallback, int min, int max) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return Math.max(min, Math.min(max, json.get(key).getAsInt()));
        } catch (RuntimeException ignored) {
            return fallback;
        }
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

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) return fallback;
        try {
            return json.get(key).getAsBoolean();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    public record CargoEntry(String cargoDefinitionId, int weight, boolean alwaysAvailable, int stockMax, int requiredProsperity) {
    }
}
