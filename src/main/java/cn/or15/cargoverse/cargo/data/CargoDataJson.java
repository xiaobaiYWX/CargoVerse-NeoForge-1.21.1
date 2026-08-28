package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Strict JSON primitives shared by cargo and production data definitions. */
public final class CargoDataJson {
    static final int SCHEMA_VERSION = 1;
    static final double MAX_MULTIPLIER = 1_000.0D;

    private CargoDataJson() {
    }

    public static void requireSchemaVersion(JsonObject json, String context) {
        int version = requiredInt(json, "schema_version", 1, Integer.MAX_VALUE, context);
        if (version != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported schema_version " + version + " in " + context
                + "; expected " + SCHEMA_VERSION);
        }
    }

    public static String requiredString(JsonObject json, String field, String context) {
        JsonPrimitive value = requiredPrimitive(json, field, context);
        if (!value.isString() || value.getAsString().isBlank()) {
            throw new IllegalArgumentException(field + " must be a non-blank string in " + context);
        }
        return value.getAsString().trim();
    }

    public static ResourceLocation requiredResourceLocation(JsonObject json, String field, String context) {
        String raw = requiredString(json, field, context);
        if (!raw.contains(":")) {
            throw new IllegalArgumentException(field + " must use a namespaced resource ID in " + context + ": " + raw);
        }
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            throw new IllegalArgumentException("Invalid resource ID for " + field + " in " + context + ": " + raw);
        }
        return id;
    }

    public static int requiredInt(JsonObject json, String field, int min, int max, String context) {
        JsonPrimitive value = requiredPrimitive(json, field, context);
        if (!value.isNumber()) {
            throw new IllegalArgumentException(field + " must be an integer in " + context);
        }
        try {
            int parsed = new BigDecimal(value.getAsString()).intValueExact();
            if (parsed < min || parsed > max) {
                throw new IllegalArgumentException(field + " must be in [" + min + ", " + max + "] in " + context);
            }
            return parsed;
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException(field + " must be an integer in " + context, exception);
        }
    }

    public static double requiredDouble(JsonObject json, String field, double min, double max, String context) {
        JsonPrimitive value = requiredPrimitive(json, field, context);
        if (!value.isNumber()) {
            throw new IllegalArgumentException(field + " must be a number in " + context);
        }
        double parsed = value.getAsDouble();
        if (!Double.isFinite(parsed) || parsed < min || parsed > max) {
            throw new IllegalArgumentException(field + " must be finite and in [" + min + ", " + max
                + "] in " + context);
        }
        return parsed;
    }

    static double optionalMultiplier(JsonObject json, String field, String context) {
        return json.has(field) ? requiredDouble(json, field, 0.0D, MAX_MULTIPLIER, context) : 1.0D;
    }

    static CargoDataText requiredText(JsonObject json, String field, String context) {
        return CargoDataText.fromJson(json.get(field), field, context);
    }

    static CargoDataText optionalText(JsonObject json, String field, String context) {
        return json.has(field) ? CargoDataText.fromJson(json.get(field), field, context) : CargoDataText.EMPTY;
    }

    static JsonObject optionalObject(JsonObject json, String field, String context) {
        if (!json.has(field)) return new JsonObject();
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException(field + " must be an object in " + context);
        }
        return value.getAsJsonObject();
    }

    static JsonArray optionalArray(JsonObject json, String field, String context) {
        if (!json.has(field)) return new JsonArray();
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException(field + " must be an array in " + context);
        }
        return value.getAsJsonArray();
    }

    static List<CargoAffixSpec> affixSpecs(JsonObject json, String field, String context) {
        JsonArray array = optionalArray(json, field, context);
        if (array.size() > CargoAffixSpec.MAX_AFFIXES) {
            throw new IllegalArgumentException(field + " exceeds " + CargoAffixSpec.MAX_AFFIXES + " entries in " + context);
        }
        List<CargoAffixSpec> values = new ArrayList<>();
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException(field + " entries must be objects in " + context);
            }
            CargoAffixSpec spec = CargoAffixSpec.fromJson(element.getAsJsonObject(), context);
            if (!ids.add(spec.id())) {
                throw new IllegalArgumentException("Duplicate affix " + spec.id() + " in " + field + " of " + context);
            }
            values.add(spec);
        }
        return List.copyOf(values);
    }

    static Set<ResourceLocation> resourceLocationSet(JsonObject json, String field, String context) {
        JsonArray array = optionalArray(json, field, context);
        Set<ResourceLocation> values = new LinkedHashSet<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException(field + " entries must be resource ID strings in " + context);
            }
            String raw = element.getAsString().trim();
            if (!raw.contains(":")) {
                throw new IllegalArgumentException(field + " entries must use namespaced resource IDs in " + context);
            }
            ResourceLocation id = ResourceLocation.tryParse(raw);
            if (id == null || !values.add(id)) {
                throw new IllegalArgumentException("Invalid or duplicate resource ID " + raw + " in " + field
                    + " of " + context);
            }
        }
        return Set.copyOf(values);
    }

    public static Set<String> stringSet(JsonObject json, String field, String context) {
        JsonArray array = optionalArray(json, field, context);
        Set<String> values = new LinkedHashSet<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException(field + " entries must be strings in " + context);
            }
            String value = element.getAsString().trim();
            if (value.isBlank() || !values.add(value)) {
                throw new IllegalArgumentException("Blank or duplicate value in " + field + " of " + context);
            }
        }
        return Set.copyOf(values);
    }

    private static JsonPrimitive requiredPrimitive(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonPrimitive()) {
            throw new IllegalArgumentException("Missing primitive field " + field + " in " + context);
        }
        return value.getAsJsonPrimitive();
    }
}
