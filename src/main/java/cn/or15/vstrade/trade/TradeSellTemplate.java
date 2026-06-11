package cn.or15.vstrade.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record TradeSellTemplate(
    ResourceLocation id,
    String displayName,
    String paymentItemId,
    double priceMultiplier,
    int priceOffset,
    int stockWeight,
    List<String> marketTags,
    String description
) {
    public static TradeSellTemplate fromJson(ResourceLocation id, JsonObject json) {
        return new TradeSellTemplate(
            id,
            optionalString(json, "display_name", id.getPath()),
            optionalString(json, "payment_item_id", ""),
            optionalDouble(json, "price_multiplier", 1.0D),
            optionalInt(json, "price_offset", 0),
            Math.max(1, optionalInt(json, "stock_weight", 1)),
            parseStringList(json.getAsJsonArray("market_tags")),
            optionalString(json, "description", "")
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("displayName", this.displayName);
        out.put("paymentItemId", this.paymentItemId);
        out.put("priceMultiplier", this.priceMultiplier);
        out.put("priceOffset", this.priceOffset);
        out.put("stockWeight", this.stockWeight);
        out.put("marketTags", new ArrayList<>(this.marketTags));
        out.put("description", this.description);
        return out;
    }

    private static String optionalString(JsonObject json, String key, String fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsString();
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

    private static List<String> parseStringList(JsonArray array) {
        List<String> out = new ArrayList<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            if (element != null && element.isJsonPrimitive()) {
                String value = element.getAsString().trim();
                if (!value.isBlank()) {
                    out.add(value);
                }
            }
        }
        return out;
    }
}
