package cn.or15.vstrade.cargo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record CargoAffixDefinition(
    ResourceLocation id,
    String name,
    String description,
    String type,
    JsonObject params
) {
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

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("name", this.name);
        out.put("description", this.description);
        out.put("type", this.type);
        out.put("params", this.params == null ? Map.of() : this.params.deepCopy());
        return out;
    }

}
