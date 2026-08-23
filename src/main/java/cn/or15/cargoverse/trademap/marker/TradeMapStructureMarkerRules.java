package cn.or15.cargoverse.trademap.marker;

import cn.or15.cargoverse.CargoVerseMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Data-pack compatibility rules mapping structure IDs or tags to predefined icon sets. */
public final class TradeMapStructureMarkerRules extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final TradeMapStructureMarkerRules INSTANCE =
        new TradeMapStructureMarkerRules();

    private volatile List<Rule> rules = List.of();

    private TradeMapStructureMarkerRules() {
        super(GSON, "trade_map_structure_markers");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects,
                         ResourceManager resources, ProfilerFiller profiler) {
        List<Rule> loaded = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> source : objects.entrySet()) {
            if (!source.getValue().isJsonObject()) {
                CargoVerseMod.LOGGER.warn("Ignoring non-object structure marker rule {}",
                    source.getKey());
                continue;
            }
            JsonObject root = source.getValue().getAsJsonObject();
            if (root.has("entries") && root.get("entries").isJsonArray()) {
                int index = 0;
                for (JsonElement entry : root.getAsJsonArray("entries")) {
                    if (entry.isJsonObject()) parse(source.getKey(), index++,
                        entry.getAsJsonObject(), loaded);
                }
            } else {
                parse(source.getKey(), 0, root, loaded);
            }
        }
        loaded.sort(Comparator.comparingInt(Rule::priority).reversed()
            .thenComparing(rule -> rule.source().toString())
            .thenComparingInt(Rule::sourceIndex));
        this.rules = List.copyOf(loaded);
        CargoVerseMod.LOGGER.info("Loaded {} trade-map structure marker rules",
            this.rules.size());
    }

    public Resolution resolve(ResourceLocation structureId, Holder<Structure> structure) {
        for (Rule rule : this.rules) {
            if (rule.matchesId(structureId)) {
                return rule.hidden
                    ? Resolution.HIDDEN : new Resolution(true, rule.iconSet,
                        rule.displayName);
            }
        }
        for (Rule rule : this.rules) {
            if (rule.matchesTag(structure)) {
                return rule.hidden
                    ? Resolution.HIDDEN : new Resolution(true, rule.iconSet,
                        rule.displayName);
            }
        }
        return new Resolution(true, TradeMapMarkerIconSets.UNKNOWN, "");
    }

    private static void parse(ResourceLocation source, int sourceIndex,
                              JsonObject json, List<Rule> output) {
        boolean hidden = booleanValue(json, "hidden", false);
        ResourceLocation iconSet = hidden ? TradeMapMarkerIconSets.UNKNOWN
            : ResourceLocation.tryParse(string(json, "icon_set", ""));
        if (!hidden && !TradeMapMarkerIconSets.isStructureIconSet(iconSet)) {
            CargoVerseMod.LOGGER.warn("Structure marker rule {}[{}] references unknown icon set {}",
                source, sourceIndex, iconSet);
            return;
        }
        List<ResourceLocation> ids = new ArrayList<>();
        List<TagKey<Structure>> tags = new ArrayList<>();
        JsonArray selectors = json.has("structures") && json.get("structures").isJsonArray()
            ? json.getAsJsonArray("structures") : new JsonArray();
        for (JsonElement selector : selectors) {
            if (!selector.isJsonPrimitive()) continue;
            String value = selector.getAsString().trim();
            boolean tag = value.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? value.substring(1) : value);
            if (id == null) continue;
            if (tag) tags.add(TagKey.create(Registries.STRUCTURE, id));
            else ids.add(id);
        }
        if (ids.isEmpty() && tags.isEmpty()) {
            CargoVerseMod.LOGGER.warn("Structure marker rule {}[{}] has no selectors",
                source, sourceIndex);
            return;
        }
        output.add(new Rule(source, sourceIndex, intValue(json, "priority", 0),
            hidden, iconSet, string(json, "display_name", ""),
            List.copyOf(ids), List.copyOf(tags)));
    }

    private static String string(JsonObject json, String key, String fallback) {
        try {
            return json.has(key) ? json.get(key).getAsString().trim() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static int intValue(JsonObject json, String key, int fallback) {
        try {
            return json.has(key) ? json.get(key).getAsInt() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static boolean booleanValue(JsonObject json, String key, boolean fallback) {
        try {
            return json.has(key) ? json.get(key).getAsBoolean() : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private record Rule(ResourceLocation source, int sourceIndex, int priority,
                        boolean hidden, ResourceLocation iconSet, String displayName,
                        List<ResourceLocation> ids, List<TagKey<Structure>> tags) {
        boolean matchesId(ResourceLocation id) {
            return this.ids.contains(id);
        }

        boolean matchesTag(Holder<Structure> structure) {
            if (structure == null) return false;
            for (TagKey<Structure> tag : this.tags) {
                if (structure.is(tag)) return true;
            }
            return false;
        }
    }

    public record Resolution(boolean visible, ResourceLocation iconSet,
                             String displayName) {
        private static final Resolution HIDDEN =
            new Resolution(false, TradeMapMarkerIconSets.UNKNOWN, "");
    }
}
