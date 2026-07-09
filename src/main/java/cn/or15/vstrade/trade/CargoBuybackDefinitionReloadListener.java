package cn.or15.vstrade.trade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CargoBuybackDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final CargoBuybackDefinitionReloadListener INSTANCE = new CargoBuybackDefinitionReloadListener();
    private volatile Map<ResourceLocation, CargoBuybackDefinition> definitions = Map.of();

    private CargoBuybackDefinitionReloadListener() {
        super(GSON, "cargo_buyback_definitions");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, CargoBuybackDefinition> loaded = new LinkedHashMap<>();
        object.forEach((id, value) -> {
            if (value != null && value.isJsonObject()) {
                loaded.put(id, CargoBuybackDefinition.fromJson(id, value.getAsJsonObject()));
            }
        });
        this.definitions = Map.copyOf(loaded);
    }

    public CargoBuybackDefinition get(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id == null ? "" : id.trim());
        return parsed == null ? null : this.definitions.get(parsed);
    }
}
