package cn.or15.cargoverse.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ShopDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final ShopDefinitionReloadListener INSTANCE = new ShopDefinitionReloadListener();

    private volatile Map<ResourceLocation, ShopDefinition> definitions = Collections.emptyMap();

    private ShopDefinitionReloadListener() {
        super(GSON, "shop_definitions");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, ShopDefinition> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            ShopDefinition definition = ShopDefinition.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
            definition.validateGoods(cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get());
            loaded.put(entry.getKey(), definition);
        }
        this.definitions = Collections.unmodifiableMap(loaded);
    }

    public ShopDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id == null ? "" : id.trim());
        return key == null ? null : this.definitions.get(key);
    }
}
