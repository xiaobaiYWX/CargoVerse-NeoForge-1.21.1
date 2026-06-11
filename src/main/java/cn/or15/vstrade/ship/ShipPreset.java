package cn.or15.vstrade.ship;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ShipPreset(
    ResourceLocation id,
    ResourceLocation template,
    String defaultName,
    String cargoType,
    List<String> affixes,
    List<String> tags,
    int offsetX,
    int offsetY,
    int offsetZ
) {
    public static ShipPreset fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation template = parseId(requiredString(json, "template"), "template", id);
        String defaultName = optionalString(json, "default_name", id.getPath());
        String cargoType = optionalString(json, "cargo_type", "");
        List<String> affixes = parseTags(json.getAsJsonArray("affixes"));
        List<String> tags = parseTags(json.getAsJsonArray("tags"));
        JsonObject offset = json.has("offset") && json.get("offset").isJsonObject() ? json.getAsJsonObject("offset") : new JsonObject();
        int offsetX = optionalInt(offset, "x", 0);
        int offsetY = optionalInt(offset, "y", 0);
        int offsetZ = optionalInt(offset, "z", 0);

        return new ShipPreset(id, template, defaultName, cargoType, affixes, tags, offsetX, offsetY, offsetZ);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("template", this.template.toString());
        out.put("defaultName", this.defaultName);
        out.put("cargoType", this.cargoType);
        out.put("affixes", new ArrayList<>(this.affixes));
        out.put("tags", new ArrayList<>(this.tags));
        out.put("offsetX", this.offsetX);
        out.put("offsetY", this.offsetY);
        out.put("offsetZ", this.offsetZ);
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

    private static ResourceLocation parseId(String value, String field, ResourceLocation presetId) {
        ResourceLocation parsed = ResourceLocation.tryParse(value);
        if (parsed == null) {
            throw new IllegalArgumentException("Invalid resource location for " + field + " in preset " + presetId + ": " + value);
        }
        return parsed;
    }

    private static List<String> parseTags(JsonArray array) {
        List<String> tags = new ArrayList<>();
        if (array == null) {
            return tags;
        }

        for (JsonElement element : array) {
            if (element != null && element.isJsonPrimitive()) {
                tags.add(element.getAsString());
            }
        }
        return tags;
    }
}
