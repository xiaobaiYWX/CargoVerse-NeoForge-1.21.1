package cn.or15.vstrade.trade;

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

public final class TradeBuyTemplateReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final TradeBuyTemplateReloadListener INSTANCE = new TradeBuyTemplateReloadListener();

    private volatile Map<ResourceLocation, TradeBuyTemplate> templates = Collections.emptyMap();

    private TradeBuyTemplateReloadListener() {
        super(GSON, "trade_buy_templates");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, TradeBuyTemplate> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }
            loaded.put(entry.getKey(), TradeBuyTemplate.fromJson(entry.getKey(), entry.getValue().getAsJsonObject()));
        }
        this.templates = Collections.unmodifiableMap(loaded);
    }

    public TradeBuyTemplate get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? null : this.templates.get(key);
    }

    public boolean has(String id) {
        return get(id) != null;
    }

    public Collection<TradeBuyTemplate> all() {
        return this.templates.values();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : this.templates.keySet()) {
            ids.add(id.toString());
        }
        return ids;
    }
}
