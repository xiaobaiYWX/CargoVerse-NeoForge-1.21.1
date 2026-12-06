package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Read facade over manufacturing definitions published with cargo data. */
public final class CargoManufacturingPlatformDefinitionReloadListener {
    public static final String DIRECTORY =
        CargoManufacturingPlatformDefinition.DIRECTORY;
    public static final CargoManufacturingPlatformDefinitionReloadListener
        INSTANCE = new CargoManufacturingPlatformDefinitionReloadListener();

    private volatile Map<ResourceLocation, CargoManufacturingPlatformDefinition>
        definitions = Map.of();

    private CargoManufacturingPlatformDefinitionReloadListener() {
    }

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

    public void replace(
        Map<ResourceLocation, CargoManufacturingPlatformDefinition> values) {
        this.definitions = Collections.unmodifiableMap(
            new LinkedHashMap<>(values));
    }

    public CargoManufacturingPlatformDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(
            id == null ? "" : id.trim());
        return key == null ? null : this.definitions.get(key);
    }

    public boolean contains(ResourceLocation id) {
        return id != null && this.definitions.containsKey(id);
    }
}
