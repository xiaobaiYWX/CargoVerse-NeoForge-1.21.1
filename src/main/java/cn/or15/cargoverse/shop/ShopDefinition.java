package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.trade.CargoType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

public record ShopDefinition(
    ResourceLocation id,
    List<Commodity> commodities
) {
    public static ShopDefinition fromJson(ResourceLocation id, JsonObject json) {
        List<Commodity> commodities = new ArrayList<>();
        Set<String> stableIds = new HashSet<>();
        if (json != null && json.has("commodity") && json.get("commodity").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("commodity");
            for (JsonElement element : array) {
                if (element != null && element.isJsonObject()) {
                    Commodity commodity = Commodity.fromJson(element.getAsJsonObject());
                    if (!commodity.id().isBlank()
                        && stableIds.add(commodity.id())
                        && !commodity.itemId().isBlank()
                        && !commodity.currencyId().isBlank()) {
                        commodities.add(commodity);
                    }
                }
            }
        }
        return new ShopDefinition(id, List.copyOf(commodities));
    }

    public record Commodity(
        String id,
        String itemId,
        String cargoType,
        String displayName,
        int count,
        int cargoUnits,
        int price,
        String currencyId,
        String requiredLicense,
        double requiredProsperity,
        int weight
    ) {
        public static Commodity fromJson(JsonObject json) {
            return new Commodity(
                string(json, "id", string(json, "item", "")),
                string(json, "item", ""),
                CargoType.normalize(string(json, "cargo_type", "")),
                string(json, "display_name", ""),
                nonNegativeInt(json, "count", 1, 1),
                nonNegativeInt(json, "cargo_units", 1, 1),
                nonNegativeInt(json, "price", 0, 0),
                string(json, "currency_id", "minecraft:emerald"),
                string(json, "required_license", "S"),
                Math.floor(nonNegativeDouble(json, "required_prosperity", 0.0D)),
                nonNegativeInt(json, "weight", 1, 1)
            );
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

        private static int nonNegativeInt(JsonObject json, String key, int fallback, int min) {
            if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return Math.max(min, json.get(key).getAsInt());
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
    }
}
