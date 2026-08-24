package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TradePointStructureBindingReloadListener extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ResourceLocation DEFAULT_DEFINITION =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "resource/default");
    private static final int MAX_WEIGHT = 1_000_000;
    public static final TradePointStructureBindingReloadListener INSTANCE =
        new TradePointStructureBindingReloadListener();

    private volatile Map<ResourceLocation, Binding> bindings = Map.of();

    private TradePointStructureBindingReloadListener() {
        super(GSON, "trade_point_structure_bindings");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects,
                         ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, Binding> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : objects.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                CargoVerseMod.LOGGER.warn(
                    "[CargoVerse] Ignoring non-object trade-point structure binding {}", entry.getKey()
                );
                continue;
            }
            Binding binding = parse(entry.getKey(), entry.getValue().getAsJsonObject());
            if (binding == null) {
                continue;
            }
            Binding previous = loaded.put(binding.structureId(), binding);
            if (previous != null) {
                CargoVerseMod.LOGGER.warn(
                    "[CargoVerse] Structure {} is configured by multiple binding files; {} replaces {}",
                    binding.structureId(), entry.getKey(), previous.sourceId()
                );
            }
        }
        this.bindings = Map.copyOf(loaded);
        CargoVerseMod.LOGGER.info(
            "[CargoVerse] Loaded {} trade-point structure bindings", this.bindings.size()
        );
    }

    public boolean contains(ResourceLocation structureId) {
        return structureId != null && this.bindings.containsKey(structureId);
    }

    public ResourceLocation selectDefinition(ResourceLocation structureId, RandomSource random) {
        Binding binding = structureId == null ? null : this.bindings.get(structureId);
        if (binding == null || binding.definitions().isEmpty()) {
            return DEFAULT_DEFINITION;
        }
        long totalWeight = 0L;
        List<WeightedDefinition> valid = new ArrayList<>();
        for (WeightedDefinition candidate : binding.definitions()) {
            if (!TradePointDefinitionReloadListener.INSTANCE.contains(candidate.id())) {
                CargoVerseMod.LOGGER.warn(
                    "[CargoVerse] Trade-point structure {} references missing definition {}; ignoring it",
                    structureId, candidate.id()
                );
                continue;
            }
            valid.add(candidate);
            totalWeight += candidate.weight();
        }
        if (valid.isEmpty() || totalWeight <= 0L) {
            return DEFAULT_DEFINITION;
        }
        long roll = Math.floorMod(random.nextLong(), totalWeight);
        for (WeightedDefinition candidate : valid) {
            roll -= candidate.weight();
            if (roll < 0L) {
                return candidate.id();
            }
        }
        return valid.get(valid.size() - 1).id();
    }

    private static Binding parse(ResourceLocation sourceId, JsonObject json) {
        ResourceLocation structureId = parseId(string(json, "structures_pool", ""));
        if (structureId == null) {
            CargoVerseMod.LOGGER.error(
                "[CargoVerse] Trade-point structure binding {} has an invalid or missing structures_pool",
                sourceId
            );
            return null;
        }

        JsonArray candidates = array(json, "trade_point_id");
        List<WeightedDefinition> definitions = new ArrayList<>();
        if (candidates != null) {
            for (JsonElement element : candidates) {
                if (element == null || !element.isJsonObject()) {
                    continue;
                }
                JsonObject row = element.getAsJsonObject();
                ResourceLocation id = parseId(string(row, "id", ""));
                if (id == null) {
                    CargoVerseMod.LOGGER.warn(
                        "[CargoVerse] Ignoring invalid trade_point_id entry in {}", sourceId
                    );
                    continue;
                }
                int weight = clamp(intValue(row, "weight", 1), 1, MAX_WEIGHT);
                definitions.add(new WeightedDefinition(id, weight));
            }
        }
        if (definitions.isEmpty()) {
            definitions = List.of(new WeightedDefinition(DEFAULT_DEFINITION, 1));
        }
        return new Binding(sourceId, structureId, List.copyOf(definitions));
    }

    private static ResourceLocation parseId(String value) {
        String safe = value == null ? "" : value.trim();
        return safe.isEmpty() ? null : ResourceLocation.tryParse(safe);
    }

    private static JsonArray array(JsonObject json, String key) {
        return json != null && json.has(key) && json.get(key).isJsonArray()
            ? json.getAsJsonArray(key)
            : null;
    }

    private static String string(JsonObject json, String key, String fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsString().trim();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int intValue(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsInt();
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Binding(
        ResourceLocation sourceId,
        ResourceLocation structureId,
        List<WeightedDefinition> definitions
    ) {
    }

    private record WeightedDefinition(ResourceLocation id, int weight) {
    }
}
