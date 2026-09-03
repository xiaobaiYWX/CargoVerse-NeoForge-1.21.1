package cn.or15.cargoverse.player;

import cn.or15.cargoverse.CargoVerseMod;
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

/** Strict, atomically published player-profile registry. */
public final class PlayerProfileDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "player_profiles";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final PlayerProfileDefinitionReloadListener INSTANCE = new PlayerProfileDefinitionReloadListener();

    private volatile Map<ResourceLocation, PlayerProfileDefinition> definitions =
        Map.of(PlayerProfileDefinition.DEFAULT_ID, PlayerProfileDefinition.DEFAULT);

    private PlayerProfileDefinitionReloadListener() {
        super(GSON, DIRECTORY);
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, PlayerProfileDefinition> prepared = parseDefinitions(objects);
        if (!prepared.containsKey(PlayerProfileDefinition.DEFAULT_ID)) {
            throw new IllegalArgumentException("Missing required player profile " + PlayerProfileDefinition.DEFAULT_ID);
        }
        this.definitions = Map.copyOf(prepared);
        CargoVerseMod.LOGGER.info("[CargoVerse] Loaded {} player profiles", prepared.size());
    }

    public PlayerProfileDefinition get() {
        return definitions.getOrDefault(PlayerProfileDefinition.DEFAULT_ID, PlayerProfileDefinition.DEFAULT);
    }

    public Map<ResourceLocation, PlayerProfileDefinition> all() {
        return definitions;
    }

    public static Map<ResourceLocation, PlayerProfileDefinition> parseDefinitions(
        Map<ResourceLocation, JsonElement> objects
    ) {
        Map<ResourceLocation, PlayerProfileDefinition> values = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException("Player profile " + entry.getKey() + " must be a JSON object");
            }
            values.put(entry.getKey(), PlayerProfileDefinition.fromJson(
                entry.getKey(), entry.getValue().getAsJsonObject()));
        }
        return Map.copyOf(values);
    }
}
