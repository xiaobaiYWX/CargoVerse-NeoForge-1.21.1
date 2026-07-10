package cn.or15.vstrade.shop;

import cn.or15.vstrade.trade.CargoType;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record ShopDefinition(
    ResourceLocation id,
    int listRefreshTime,
    int restockTime,
    int listCount,
    List<Commodity> commodities
) {
    public static ShopDefinition fromJson(ResourceLocation id, JsonObject json) {
        int listRefreshTime = positiveInt(json, "list_refresh_time", 24000);
        int restockTime = positiveInt(json, "restock_time", 24000);
        int listCount = positiveInt(json, "list_count", 5);
        List<Commodity> commodities = new ArrayList<>();
        if (json != null && json.has("commodity") && json.get("commodity").isJsonArray()) {
            JsonArray array = json.getAsJsonArray("commodity");
            for (JsonElement element : array) {
                if (element != null && element.isJsonObject()) {
                    Commodity commodity = Commodity.fromJson(element.getAsJsonObject());
                    if (!commodity.itemId().isBlank() && !commodity.currencyId().isBlank()) {
                        commodities.add(commodity);
                    }
                }
            }
        }
        return new ShopDefinition(id, listRefreshTime, restockTime, listCount, List.copyOf(commodities));
    }

    private static int positiveInt(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            int value = json.get(key).getAsInt();
            return value > 0 ? value : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    public record Commodity(
        String itemId,
        String cargoType,
        String displayName,
        int count,
        int price,
        String currencyId,
        String requiredLicense,
        double requiredProsperity,
        int maxPurchase,
        int weight
    ) {
        public static Commodity fromJson(JsonObject json) {
            return new Commodity(
                string(json, "item", ""),
                CargoType.normalize(string(json, "cargo_type", "")),
                string(json, "display_name", ""),
                nonNegativeInt(json, "count", 1, 1),
                nonNegativeInt(json, "price", 0, 0),
                string(json, "currency_id", "minecraft:emerald"),
                string(json, "required_license", "S"),
                nonNegativeDouble(json, "required_prosperity", 0.0D),
                nonNegativeInt(json, "max_purchase", 0, 0),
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
