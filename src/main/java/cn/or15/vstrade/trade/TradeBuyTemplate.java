package cn.or15.vstrade.trade;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record TradeBuyTemplate(
    ResourceLocation id,
    String displayName,
    List<String> requiredAffixes,
    Map<String, Double> bonusAffixes,
    String paymentItemId,
    double priceMultiplier,
    int priceOffset,
    boolean rejectInvalid,
    List<String> marketTags,
    String description
) {
    public static TradeBuyTemplate fromJson(ResourceLocation id, JsonObject json) {
        return new TradeBuyTemplate(
            id,
            optionalString(json, "display_name", id.getPath()),
            parseStringList(json.getAsJsonArray("required_affixes")),
            parseDoubleMap(json.getAsJsonObject("bonus_affixes")),
            optionalString(json, "payment_item_id", ""),
            optionalDouble(json, "price_multiplier", 1.0D),
            optionalInt(json, "price_offset", 0),
            optionalBoolean(json, "reject_invalid", true),
            parseStringList(json.getAsJsonArray("market_tags")),
            optionalString(json, "description", "")
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("displayName", this.displayName);
        out.put("requiredAffixes", new ArrayList<>(this.requiredAffixes));
        out.put("bonusAffixes", new LinkedHashMap<>(this.bonusAffixes));
        out.put("paymentItemId", this.paymentItemId);
        out.put("priceMultiplier", this.priceMultiplier);
        out.put("priceOffset", this.priceOffset);
        out.put("rejectInvalid", this.rejectInvalid);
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

    private static boolean optionalBoolean(JsonObject json, String key, boolean fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsBoolean();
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

    private static Map<String, Double> parseDoubleMap(JsonObject json) {
        Map<String, Double> out = new LinkedHashMap<>();
        if (json == null) {
            return out;
        }
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getValue() != null && entry.getValue().isJsonPrimitive()) {
                out.put(entry.getKey(), entry.getValue().getAsDouble());
            }
        }
        return out;
    }
}
