package cn.or15.cargoverse.currency;

import cn.or15.cargoverse.CargoVerseMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CurrencyDefinitionReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final CurrencyDefinitionReloadListener INSTANCE = new CurrencyDefinitionReloadListener();
    private volatile Map<ResourceLocation, CurrencyDefinition> definitions = Collections.emptyMap();

    private CurrencyDefinitionReloadListener() {
        super(GSON, "currency_groups");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, CurrencyDefinition> loaded = parseDefinitions(objects, true);
        this.definitions = Collections.unmodifiableMap(loaded);
        CargoVerseMod.LOGGER.info("[CargoVerse] Loaded {} currency groups", loaded.size());
    }

    public static Map<ResourceLocation, CurrencyDefinition> parseDefinitions(
        Map<ResourceLocation, JsonElement> objects, boolean logFailures) {
        Map<ResourceLocation, CurrencyDefinition> loaded = new LinkedHashMap<>();
        objects.forEach((id, element) -> {
            try {
                if (element != null && element.isJsonObject()) {
                    CurrencyDefinition definition = CurrencyDefinition.fromJson(id, element.getAsJsonObject());
                    for (CurrencyDefinition.Denomination denomination : definition.denominations()) {
                        if (!BuiltInRegistries.ITEM.containsKey(denomination.item())) {
                            throw new IllegalArgumentException("Unknown denomination item " + denomination.item());
                        }
                    }
                    loaded.put(id, definition);
                }
            } catch (RuntimeException exception) {
                if (logFailures) {
                    CargoVerseMod.LOGGER.error("[CargoVerse] Failed to load currency group {}: {}", id, exception.getMessage());
                }
            }
        });
        return loaded;
    }

    public CurrencyDefinition get(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id == null ? "" : id.trim());
        return key == null ? null : this.definitions.get(key);
    }
}
