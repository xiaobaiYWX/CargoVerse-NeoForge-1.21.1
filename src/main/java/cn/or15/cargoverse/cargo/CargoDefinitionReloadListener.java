package cn.or15.cargoverse.cargo;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CargoDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final CargoDefinitionReloadListener INSTANCE = new CargoDefinitionReloadListener();

    private volatile Map<ResourceLocation, CargoDefinition> definitions = Collections.emptyMap();
    private volatile long revision;

    private CargoDefinitionReloadListener() {
        super(GSON, "cargo_definitions");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        CargoStructurePreviewSnapshot.clearCache();
        Map<ResourceLocation, CargoDefinition> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            CargoDefinition definition = CargoDefinition.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
            loaded.put(entry.getKey(), definition);
        }
        this.definitions = Collections.unmodifiableMap(loaded);
        this.revision++;
    }

    public CargoDefinition get(ResourceLocation id) {
        return this.definitions.get(id);
    }

    public CargoDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? null : get(key);
    }

    public boolean has(String id) {
        return get(id) != null;
    }

    public CargoAffixDefinition getAffixDefinition(String cargoDefinitionId, String affixId) {
        CargoDefinition definition = get(cargoDefinitionId);
        return definition == null ? null : definition.affixDefinition(affixId);
    }

    public CargoAffixDefinition getAffixDefinition(String cargoDefinitionId, String cargoType, String affixId) {
        CargoDefinition definition = get(cargoDefinitionId);
        return definition == null ? null : definition.affixDefinition(cargoType, affixId);
    }

    public Collection<CargoDefinition> all() {
        return this.definitions.values();
    }

    public long revision() {
        return this.revision;
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : this.definitions.keySet()) {
            ids.add(id.toString());
        }
        return ids;
    }
}
