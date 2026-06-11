package cn.or15.vstrade.connector;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Map;

public final class ConnectorConfigReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final ConnectorConfigReloadListener INSTANCE = new ConnectorConfigReloadListener();
    private static final ResourceLocation CONFIG_ID = ResourceLocation.fromNamespaceAndPath("vs_trade", "connector_config");

    private volatile ConnectorConfig config = ConnectorConfig.DEFAULT;

    private ConnectorConfigReloadListener() {
        super(GSON, "connector");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> object, ResourceManager resourceManager, ProfilerFiller profiler) {
        JsonElement element = object.get(CONFIG_ID);
        if (element != null && element.isJsonObject()) {
            this.config = ConnectorConfig.fromJson(CONFIG_ID, element.getAsJsonObject());
            return;
        }

        if (!object.isEmpty()) {
            for (Map.Entry<ResourceLocation, JsonElement> entry : object.entrySet()) {
                if (entry.getValue() != null && entry.getValue().isJsonObject()) {
                    this.config = ConnectorConfig.fromJson(entry.getKey(), entry.getValue().getAsJsonObject());
                    return;
                }
            }
        }

        this.config = ConnectorConfig.DEFAULT;
    }

    public ConnectorConfig get() {
        return this.config;
    }
}
