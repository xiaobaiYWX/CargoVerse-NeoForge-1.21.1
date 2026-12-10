package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read facade over manufacturing definitions published with cargo data. */
public final class CargoManufacturingPlatformDefinitionReloadListener {
    private CargoManufacturingPlatformDefinitionReloadListener() {}

    public static Map<ResourceLocation, CargoManufacturingPlatformDefinition>
    parseDefinitions(Map<ResourceLocation, JsonElement> objects,
                     CargoDataSet cargo) {
        Map<ResourceLocation, CargoManufacturingPlatformDefinition> loaded =
            new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry
            : objects.entrySet()) {
            if (entry.getValue() == null
                || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException(
                    "Cargo manufacturing platform definition "
                        + entry.getKey() + " must be a JSON object");
            }
            loaded.put(entry.getKey(),
                CargoManufacturingPlatformDefinition.fromJson(entry.getKey(),
                    entry.getValue().getAsJsonObject(), cargo));
        }
        return Collections.unmodifiableMap(loaded);
    }

}
