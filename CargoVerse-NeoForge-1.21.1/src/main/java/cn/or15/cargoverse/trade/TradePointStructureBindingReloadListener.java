package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read facade and strict parser for world-structure to trade-point bindings. */
public final class TradePointStructureBindingReloadListener {
    public static final String DIRECTORY = "trade_point_structure_bindings";
    public static final TradePointStructureBindingReloadListener INSTANCE =
        new TradePointStructureBindingReloadListener();

    private static final ResourceLocation DEFAULT_DEFINITION =
        ResourceLocation.parse(TradePointIds.DEFAULT);
    private static final Set<String> CATEGORIES = Set.of("factory", "market", "resource");
    private static final Set<String> ROOT_FIELDS = Set.of(
        "schema_version", "structure", "trade_point_definitions"
    );
    private static final Set<String> CANDIDATE_FIELDS = Set.of("weight", "definition");
    private static final int SCHEMA_VERSION = 1;
    private static final int MAX_CANDIDATES = 256;
    private static final int MAX_WEIGHT = 1_000_000;

    private TradePointStructureBindingReloadListener() {
    }

    public static Map<ResourceLocation, Binding> parseDefinitions(
        Map<ResourceLocation, JsonElement> resources,
        Map<ResourceLocation, TradePointDefinition> tradePoints
    ) {
        Map<ResourceLocation, Binding> loaded = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            ResourceLocation sourceId = entry.getKey();
            String category = category(sourceId);
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                throw invalid(sourceId, "root must be a JSON object");
            }
            JsonObject json = entry.getValue().getAsJsonObject();
            requireExactFields(json, ROOT_FIELDS, sourceId + " root");
            int schemaVersion = requiredInt(json, "schema_version", sourceId);
            if (schemaVersion != SCHEMA_VERSION) {
                throw invalid(sourceId, "schema_version must be " + SCHEMA_VERSION);
            }

            ResourceLocation structureId = requiredId(json, "structure", sourceId);
            JsonArray candidates = requiredArray(json, "trade_point_definitions", sourceId);
            if (candidates.isEmpty() || candidates.size() > MAX_CANDIDATES) {
                throw invalid(sourceId, "trade_point_definitions must contain 1.."
                    + MAX_CANDIDATES + " entries");
            }

            List<WeightedDefinition> definitions = new ArrayList<>(candidates.size());
            Set<ResourceLocation> seenDefinitions = new HashSet<>();
            for (int index = 0; index < candidates.size(); index++) {
                JsonElement element = candidates.get(index);
                String context = sourceId + " trade_point_definitions[" + index + "]";
                if (element == null || !element.isJsonObject()) {
                    throw new IllegalArgumentException(context + " must be an object");
                }
                JsonObject row = element.getAsJsonObject();
                requireExactFields(row, CANDIDATE_FIELDS, context);
                int weight = requiredInt(row, "weight", context);
                if (weight < 1 || weight > MAX_WEIGHT) {
                    throw new IllegalArgumentException(context + " weight must be within 1.."
                        + MAX_WEIGHT);
                }
                ResourceLocation definitionId = requiredId(row, "definition", context);
                if (!seenDefinitions.add(definitionId)) {
                    throw new IllegalArgumentException(context + " duplicates definition "
                        + definitionId);
                }
                if (!category.equals(firstPathSegment(definitionId))) {
                    throw new IllegalArgumentException(context + " definition " + definitionId
                        + " must belong to the " + category + " category");
                }
                if (!tradePoints.containsKey(definitionId)) {
                    throw new IllegalArgumentException(context + " references unknown trade point "
                        + definitionId);
                }
                definitions.add(new WeightedDefinition(definitionId, weight));
            }

            Binding binding = new Binding(sourceId, category, structureId,
                List.copyOf(definitions));
            Binding previous = loaded.putIfAbsent(structureId, binding);
            if (previous != null) {
                throw new IllegalArgumentException("World structure " + structureId
                    + " is bound by both " + previous.sourceId() + " and " + sourceId);
            }
        }
        return Map.copyOf(loaded);
    }

    public boolean contains(ResourceLocation structureId) {
        return structureId != null && bindings().containsKey(structureId);
    }

    public ResourceLocation selectDefinition(ResourceLocation structureId, RandomSource random) {
        Binding binding = structureId == null ? null : bindings().get(structureId);
        if (binding == null) {
            return DEFAULT_DEFINITION;
        }
        long totalWeight = binding.definitions().stream()
            .mapToLong(WeightedDefinition::weight)
            .sum();
        long roll = Math.floorMod(random.nextLong(), totalWeight);
        for (WeightedDefinition candidate : binding.definitions()) {
            roll -= candidate.weight();
            if (roll < 0L) {
                return candidate.definition();
            }
        }
        return binding.definitions().getLast().definition();
    }

    public Map<ResourceLocation, Binding> all() {
        return bindings();
    }

    private static Map<ResourceLocation, Binding> bindings() {
        return CargoDataReloadListener.INSTANCE.snapshot().structureBindings();
    }

    private static String category(ResourceLocation sourceId) {
        String path = sourceId.getPath();
        int slash = path.indexOf('/');
        String category = slash < 0 ? path : path.substring(0, slash);
        if (!CATEGORIES.contains(category) || slash < 0 || slash == path.length() - 1) {
            throw invalid(sourceId,
                "path must be <factory|market|resource>/<binding_name>.json");
        }
        return category;
    }

    private static String firstPathSegment(ResourceLocation id) {
        String path = id.getPath();
        int slash = path.indexOf('/');
        return slash < 0 ? path : path.substring(0, slash);
    }

    private static void requireExactFields(JsonObject json, Set<String> expected,
                                           String context) {
        Set<String> actual = json.keySet();
        if (!actual.equals(expected)) {
            Set<String> missing = new HashSet<>(expected);
            missing.removeAll(actual);
            Set<String> unknown = new HashSet<>(actual);
            unknown.removeAll(expected);
            throw new IllegalArgumentException(context + " has incomplete schema; missing="
                + missing + ", unknown=" + unknown);
        }
    }

    private static int requiredInt(JsonObject json, String key, Object context) {
        if (!json.get(key).isJsonPrimitive()
            || !json.getAsJsonPrimitive(key).isNumber()) {
            throw new IllegalArgumentException(context + " field " + key
                + " must be an integer");
        }
        try {
            return json.get(key).getAsBigDecimal().intValueExact();
        } catch (ArithmeticException | NumberFormatException exception) {
            throw new IllegalArgumentException(context + " field " + key
                + " must be an integer", exception);
        }
    }

    private static ResourceLocation requiredId(JsonObject json, String key, Object context) {
        if (!json.get(key).isJsonPrimitive()
            || !json.getAsJsonPrimitive(key).isString()) {
            throw new IllegalArgumentException(context + " field " + key
                + " must be a resource location string");
        }
        ResourceLocation id = ResourceLocation.tryParse(json.get(key).getAsString().trim());
        if (id == null) {
            throw new IllegalArgumentException(context + " field " + key
                + " is not a valid resource location");
        }
        return id;
    }

    private static JsonArray requiredArray(JsonObject json, String key, Object context) {
        if (!json.get(key).isJsonArray()) {
            throw new IllegalArgumentException(context + " field " + key
                + " must be an array");
        }
        return json.getAsJsonArray(key);
    }

    private static IllegalArgumentException invalid(ResourceLocation sourceId, String message) {
        return new IllegalArgumentException("Invalid trade-point structure binding " + sourceId
            + ": " + message);
    }

    public record Binding(
        ResourceLocation sourceId,
        String category,
        ResourceLocation structureId,
        List<WeightedDefinition> definitions
    ) {
        public Binding {
            definitions = List.copyOf(definitions);
        }
    }

    public record WeightedDefinition(ResourceLocation definition, int weight) {
    }
}
