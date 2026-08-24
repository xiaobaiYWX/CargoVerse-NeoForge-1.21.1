package cn.or15.cargoverse.trade;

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

public final class TradePointDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final TradePointDefinitionReloadListener INSTANCE = new TradePointDefinitionReloadListener();

    private volatile Map<ResourceLocation, TradePointDefinition> definitions = Map.of();
    private volatile long revision;

    private TradePointDefinitionReloadListener() {
        super(GSON, "trade_points/type");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, TradePointDefinition> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            loaded.put(entry.getKey(), TradePointDefinition.fromJson(entry.getKey(), entry.getValue().getAsJsonObject()));
        }
        this.definitions = Map.copyOf(loaded);
        this.revision++;
    }

    public TradePointDefinition get(String tradePointId) {
        ResourceLocation id = resolveId(tradePointId);
        TradePointDefinition definition = this.definitions.get(id);
        return definition == null ? TradePointDefinition.fallback(id) : definition;
    }

    public boolean contains(ResourceLocation id) {
        return id != null && this.definitions.containsKey(id);
    }

    public long revision() {
        return this.revision;
    }

    private static ResourceLocation resolveId(String tradePointId) {
        String safe = tradePointId == null ? "" : tradePointId.trim();
        if (safe.isBlank()) {
            return ResourceLocation.fromNamespaceAndPath("cargoverse", "resource/default");
        }
        ResourceLocation parsed = ResourceLocation.tryParse(safe);
        if (parsed != null) {
            return parsed;
        }
        ResourceLocation namespaced = ResourceLocation.tryParse("cargoverse:" + safe);
        return namespaced == null ? ResourceLocation.fromNamespaceAndPath("cargoverse", "resource/default") : namespaced;
    }
}
