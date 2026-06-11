package cn.or15.vstrade.cargo;

import cn.or15.vstrade.ship.ShipPreset;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CargoDefinition(
    ResourceLocation id,
    ResourceLocation template,
    String displayName,
    String cargoType,
    List<String> affixes,
    int baseBuyPrice,
    int baseSellPrice,
    String currencyId,
    int maxOwned,
    int offsetX,
    int offsetY,
    int offsetZ,
    List<String> tags
) {
    public static CargoDefinition fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation template = parseId(requiredString(json, "template"), "template", id);
        JsonObject offset = json.has("offset") && json.get("offset").isJsonObject() ? json.getAsJsonObject("offset") : new JsonObject();
        return new CargoDefinition(
            id,
            template,
            optionalString(json, "display_name", optionalString(json, "default_name", id.getPath())),
            optionalString(json, "cargo_type", ""),
            parseStringList(json.getAsJsonArray("affixes")),
            Math.max(0, optionalInt(json, "base_buy_price", optionalInt(json, "base_price", 0))),
            Math.max(0, optionalInt(json, "base_sell_price", optionalInt(json, "buy_base_price", 0))),
            optionalString(json, "currency_id", optionalString(json, "payment_item_id", "")),
            Math.max(1, optionalInt(json, "max_owned", 1)),
            optionalInt(offset, "x", 0),
            optionalInt(offset, "y", 0),
            optionalInt(offset, "z", 0),
            parseStringList(json.getAsJsonArray("tags"))
        );
    }

    public ShipPreset asPreset() {
        return new ShipPreset(id, template, displayName, cargoType, affixes, tags, offsetX, offsetY, offsetZ);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("template", this.template.toString());
        out.put("displayName", this.displayName);
        out.put("cargoType", this.cargoType);
        out.put("affixes", new ArrayList<>(this.affixes));
        out.put("baseBuyPrice", this.baseBuyPrice);
        out.put("baseSellPrice", this.baseSellPrice);
        out.put("currencyId", this.currencyId);
        out.put("maxOwned", this.maxOwned);
        out.put("offsetX", this.offsetX);
        out.put("offsetY", this.offsetY);
        out.put("offsetZ", this.offsetZ);
        out.put("tags", new ArrayList<>(this.tags));
        return out;
    }

    private static String requiredString(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            throw new IllegalArgumentException("Missing required string field: " + key);
        }
        return json.get(key).getAsString();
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

    private static ResourceLocation parseId(String value, String field, ResourceLocation definitionId) {
        ResourceLocation parsed = ResourceLocation.tryParse(value);
        if (parsed == null) {
            throw new IllegalArgumentException("Invalid resource location for " + field + " in cargo definition " + definitionId + ": " + value);
        }
        return parsed;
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
