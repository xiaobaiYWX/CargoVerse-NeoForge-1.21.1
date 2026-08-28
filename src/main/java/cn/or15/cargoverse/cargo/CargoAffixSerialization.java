package cn.or15.cargoverse.cargo;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Serialization for resolved cargo-only affix definitions captured in a good snapshot. */
public final class CargoAffixSerialization {
    private static final Gson GSON = new Gson();

    private CargoAffixSerialization() {}

    public static String encode(List<CargoAffixDefinition> definitions) {
        JsonArray array = new JsonArray();
        if (definitions == null) return GSON.toJson(array);
        for (CargoAffixDefinition affix : definitions) {
            if (affix == null || affix.id() == null) continue;
            JsonObject json = new JsonObject();
            json.addProperty("key", affix.id().getPath());
            json.addProperty("id", affix.id().toString());
            json.addProperty("name", affix.name());
            json.addProperty("description", affix.description());
            json.addProperty("type", affix.type());
            json.add("params", affix.params() == null ? new JsonObject() : affix.params().deepCopy());
            array.add(json);
        }
        return GSON.toJson(array);
    }

    public static CargoAffixDefinition find(String jsonText, String affixId) {
        String wanted = safe(affixId);
        if (wanted.isBlank() || safe(jsonText).isBlank()) return null;
        try {
            JsonArray array = GSON.fromJson(jsonText, JsonArray.class);
            if (array == null) return null;
            for (JsonElement element : array) {
                if (element == null || !element.isJsonObject()) continue;
                JsonObject json = element.getAsJsonObject();
                String key = string(json, "key");
                String storedId = string(json, "id");
                ResourceLocation parsed = ResourceLocation.tryParse(storedId);
                if (!wanted.equals(key) && !wanted.equals(storedId)
                    && (parsed == null || !wanted.equals(parsed.getPath()))) continue;
                if (parsed == null) return null;
                JsonObject params = json.has("params") && json.get("params").isJsonObject()
                    ? json.getAsJsonObject("params").deepCopy() : new JsonObject();
                return new CargoAffixDefinition(parsed, string(json, "name"), string(json, "description"),
                    string(json, "type"), params);
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    private static String string(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : "";
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
