package cn.or15.vstrade.cargo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CargoAffixDefinition(
    ResourceLocation id,
    String name,
    String description,
    String type,
    JsonObject params
) {
    public static CargoAffixDefinition fromJson(ResourceLocation id, JsonObject json) {
        String name = optionalString(json, "name", id.getPath());
        String description = optionalString(json, "description", "");
        String type = requiredString(json, "type");
        JsonObject params = json.has("params") && json.get("params").isJsonObject() ? json.getAsJsonObject("params").deepCopy() : new JsonObject();
        return new CargoAffixDefinition(id, name, description, type, params);
    }

    public double paramAsDouble(String key, double fallback) {
        if (this.params == null || !this.params.has(key)) {
            return fallback;
        }
        JsonElement element = this.params.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsDouble() : fallback;
    }

    public int paramAsInt(String key, int fallback) {
        if (this.params == null || !this.params.has(key)) {
            return fallback;
        }
        JsonElement element = this.params.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsInt() : fallback;
    }

    public String paramAsString(String key, String fallback) {
        if (this.params == null || !this.params.has(key)) {
            return fallback;
        }
        JsonElement element = this.params.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
    }

    public List<String> paramAsStringList(String key) {
        List<String> out = new ArrayList<>();
        if (this.params == null || !this.params.has(key)) {
            return out;
        }
        JsonElement element = this.params.get(key);
        if (element == null) {
            return out;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                if (child != null && child.isJsonPrimitive()) {
                    String value = child.getAsString();
                    if (value != null && !value.isBlank()) {
                        out.add(value.trim());
                    }
                }
            }
            return out;
        }
        if (element.isJsonPrimitive()) {
            String raw = element.getAsString();
            if (raw != null && !raw.isBlank()) {
                for (String token : raw.split("[,\\s]+")) {
                    if (!token.isBlank()) {
                        out.add(token.trim());
                    }
                }
            }
        }
        return out;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("name", this.name);
        out.put("description", this.description);
        out.put("type", this.type);
        out.put("params", this.params == null ? Map.of() : this.params.deepCopy());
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
}
