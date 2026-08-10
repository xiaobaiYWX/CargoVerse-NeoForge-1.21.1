package cn.or15.cargoverse.cargo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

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

}
