package cn.or15.vstrade.ship;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ShipPresetReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final ShipPresetReloadListener INSTANCE = new ShipPresetReloadListener();

    private volatile Map<ResourceLocation, ShipPreset> presets = Collections.emptyMap();

    private ShipPresetReloadListener() {
        super(GSON, "ship_presets");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, ShipPreset> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            ShipPreset preset = ShipPreset.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
            loaded.put(entry.getKey(), preset);
        }
        this.presets = Collections.unmodifiableMap(loaded);
    }

    public ShipPreset get(ResourceLocation id) {
        return this.presets.get(id);
    }

    public ShipPreset get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? null : get(key);
    }

    public boolean has(String id) {
        return get(id) != null;
    }

    public Collection<ShipPreset> all() {
        return this.presets.values();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : this.presets.keySet()) {
            ids.add(id.toString());
        }
        return ids;
    }
}
