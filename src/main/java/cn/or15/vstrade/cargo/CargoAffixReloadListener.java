package cn.or15.vstrade.cargo;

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

public final class CargoAffixReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final CargoAffixReloadListener INSTANCE = new CargoAffixReloadListener();

    private volatile Map<ResourceLocation, CargoAffixDefinition> affixes = Collections.emptyMap();

    private CargoAffixReloadListener() {
        super(GSON, "cargo_affixes");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, CargoAffixDefinition> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            CargoAffixDefinition definition = CargoAffixDefinition.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
            loaded.put(entry.getKey(), definition);
        }
        this.affixes = Collections.unmodifiableMap(loaded);
    }

    public CargoAffixDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? null : this.affixes.get(key);
    }

    public CargoAffixDefinition get(ResourceLocation id) {
        return this.affixes.get(id);
    }

    public boolean has(String id) {
        return get(id) != null;
    }

    public Collection<CargoAffixDefinition> all() {
        return this.affixes.values();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : this.affixes.keySet()) {
            ids.add(id.toString());
        }
        return ids;
    }
}
