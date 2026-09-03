package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Atomic read facade for item-vending-machine shop definitions. */
public final class ItemShopDefinitionReloadListener {
    public static final String DIRECTORY = ItemShopDefinition.DIRECTORY;
    public static final ItemShopDefinitionReloadListener INSTANCE =
        new ItemShopDefinitionReloadListener();

    private volatile Map<ResourceLocation, ItemShopDefinition> definitions =
        Map.of();

    private ItemShopDefinitionReloadListener() {
    }

    public static Map<ResourceLocation, ItemShopDefinition> parseDefinitions(
        Map<ResourceLocation, JsonElement> objects, CargoDataSet cargo) {
        Map<ResourceLocation, ItemShopDefinition> loaded =
            new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry
            : objects.entrySet()) {
            if (entry.getValue() == null
                || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException("Item shop definition "
                    + entry.getKey() + " must be a JSON object");
            }
            ItemShopDefinition definition = ItemShopDefinition.fromJson(
                entry.getKey(), entry.getValue().getAsJsonObject(), cargo);
            loaded.put(entry.getKey(), definition);
        }
        return Collections.unmodifiableMap(loaded);
    }

    public void replace(Map<ResourceLocation, ItemShopDefinition> values) {
        this.definitions = Collections.unmodifiableMap(
            new LinkedHashMap<>(values));
    }

    public ItemShopDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(
            id == null ? "" : id.trim());
        return key == null ? null : this.definitions.get(key);
    }

    public boolean contains(ResourceLocation id) {
        return id != null && this.definitions.containsKey(id);
    }
}
