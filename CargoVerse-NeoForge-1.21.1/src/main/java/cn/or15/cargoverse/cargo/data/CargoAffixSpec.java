package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** Data-layer affix reference with the complete parameter payload preserved. */
public final class CargoAffixSpec {
    public static final int MAX_AFFIXES = 5;
    private static final Set<ResourceLocation> SUPPORTED_IDS = Set.of(
        id("time_limit"),
        id("moisture_proof"),
        id("cold_proof"),
        id("keep_upright"),
        id("fragile"),
        id("cold_chain"),
        id("height_limit"),
        id("light_sensitive"),
        id("radioactive"),
        id("flammable")
    );

    private final ResourceLocation id;
    private final JsonObject parameters;

    private CargoAffixSpec(ResourceLocation id, JsonObject parameters) {
        this.id = id;
        this.parameters = parameters.deepCopy();
    }

    public static CargoAffixSpec fromJson(JsonObject json, String context) {
        ResourceLocation id = CargoDataJson.requiredResourceLocation(json, "id", context);
        requireSupported(id, context);
        JsonObject parameters = json.deepCopy();
        parameters.remove("id");
        validateFiniteNumbers(parameters, context + " affix " + id);
        return new CargoAffixSpec(id, parameters);
    }

    public static void requireSupported(ResourceLocation id, String context) {
        if (!SUPPORTED_IDS.contains(id)) {
            throw new IllegalArgumentException("Unknown cargo affix " + id + " in " + context);
        }
    }

    public ResourceLocation id() {
        return this.id;
    }

    public JsonObject parameters() {
        return this.parameters.deepCopy();
    }

    public static Set<ResourceLocation> supportedIds() {
        return SUPPORTED_IDS;
    }

    private static void validateFiniteNumbers(JsonElement element, String context) {
        if (element == null || element.isJsonNull()) return;
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            double value = element.getAsDouble();
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Non-finite affix parameter in " + context);
            }
            return;
        }
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(value -> validateFiniteNumbers(value, context));
            return;
        }
        if (element.isJsonObject()) {
            element.getAsJsonObject().entrySet().forEach(entry ->
                validateFiniteNumbers(entry.getValue(), context + "." + entry.getKey()));
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("cargoverse", path);
    }
}
