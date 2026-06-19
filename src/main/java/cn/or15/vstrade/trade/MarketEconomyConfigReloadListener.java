package cn.or15.vstrade.trade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Map;

public final class MarketEconomyConfigReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final MarketEconomyConfigReloadListener INSTANCE = new MarketEconomyConfigReloadListener();
    private static final ResourceLocation CONFIG_ID = ResourceLocation.fromNamespaceAndPath("create_cargoverse", "economy_config");

    private volatile MarketEconomyConfig config = MarketEconomyConfig.DEFAULT;

    private MarketEconomyConfigReloadListener() {
        super(GSON, "market_economy");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        JsonElement element = object.get(CONFIG_ID);
        if (element != null && element.isJsonObject()) {
            this.config = MarketEconomyConfig.fromJson(CONFIG_ID, element.getAsJsonObject());
            return;
        }

        if (!object.isEmpty()) {
            for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
                if (entry.getValue() != null && entry.getValue().isJsonObject()) {
                    this.config = MarketEconomyConfig.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
                    return;
                }
            }
        }

        this.config = MarketEconomyConfig.DEFAULT;
    }

    public MarketEconomyConfig get() {
        return this.config;
    }
}


