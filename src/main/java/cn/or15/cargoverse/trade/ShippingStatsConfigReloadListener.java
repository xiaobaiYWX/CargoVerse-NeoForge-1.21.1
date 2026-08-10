package cn.or15.cargoverse.trade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Map;

public final class ShippingStatsConfigReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final ShippingStatsConfigReloadListener INSTANCE = new ShippingStatsConfigReloadListener();
    private static final ResourceLocation CONFIG_ID = ResourceLocation.fromNamespaceAndPath("cargoverse", "default");

    private volatile ShippingStatsConfig config = ShippingStatsConfig.DEFAULT;

    private ShippingStatsConfigReloadListener() {
        super(GSON, "shipping_stats_config");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        JsonElement element = object.get(CONFIG_ID);
        if (element != null && element.isJsonObject()) {
            this.config = ShippingStatsConfig.fromJson(element.getAsJsonObject());
            return;
        }

        if (!object.isEmpty()) {
            for (JsonElement candidate : object.values()) {
                if (candidate != null && candidate.isJsonObject()) {
                    this.config = ShippingStatsConfig.fromJson(candidate.getAsJsonObject());
                    return;
                }
            }
        }

        this.config = ShippingStatsConfig.DEFAULT;
    }

    public ShippingStatsConfig get() {
        return this.config;
    }
}
