package cn.or15.vstrade.cargo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record CargoDefinition(
    ResourceLocation id,
    ResourceLocation template,
    String displayName,
    String cargoType,
    String cargoLevel,
    List<String> affixes,
    Map<String, CargoAffixDefinition> inlineAffixes,
    int baseBuyPrice,
    int baseSellPrice,
    int licenseExperience,
    String currencyId,
    int maxOwned,
    int maxIntegrity,
    int offsetX,
    int offsetY,
    int offsetZ,
    List<String> tags
) {
    public static CargoDefinition fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation template = parseId(requiredString(json, "template"), "template", id);
        JsonObject offset = json.has("offset") && json.get("offset").isJsonObject() ? json.getAsJsonObject("offset") : new JsonObject();
        return new CargoDefinition(
            id,
            template,
            optionalString(json, "display_name", optionalString(json, "default_name", id.getPath())),
            optionalString(json, "cargo_type", ""),
            CargoLevel.normalize(optionalString(json, "cargo_level", optionalString(json, "level", CargoLevel.DEFAULT))),
            parseAffixIds(json.getAsJsonArray("affixes")),
            parseInlineAffixes(id, json.getAsJsonArray("affixes")),
            Math.max(0, optionalInt(json, "base_buy_price", optionalInt(json, "base_price", 0))),
            Math.max(0, optionalInt(json, "base_sell_price", optionalInt(json, "buy_base_price", 0))),
            Math.max(0, optionalInt(json, "license_experience", optionalInt(json, "experience", 0))),
            optionalString(json, "currency_id", optionalString(json, "payment_item_id", "")),
            Math.max(1, optionalInt(json, "max_owned", 1)),
            Math.max(1, optionalInt(json, "max_integrity", 100)),
            optionalInt(offset, "x", 0),
            optionalInt(offset, "y", 0),
            optionalInt(offset, "z", 0),
            parseStringList(json.getAsJsonArray("tags"))
        );
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", this.id.toString());
        out.put("template", this.template.toString());
        out.put("displayName", this.displayName);
        out.put("cargoType", this.cargoType);
        out.put("cargoLevel", this.cargoLevel);
        out.put("affixes", new ArrayList<>(this.affixes));
        out.put("inlineAffixes", new LinkedHashMap<>(this.inlineAffixes));
        out.put("baseBuyPrice", this.baseBuyPrice);
        out.put("baseSellPrice", this.baseSellPrice);
        out.put("licenseExperience", this.licenseExperience);
        out.put("currencyId", this.currencyId);
        out.put("maxOwned", this.maxOwned);
        out.put("maxIntegrity", this.maxIntegrity);
        out.put("offsetX", this.offsetX);
        out.put("offsetY", this.offsetY);
        out.put("offsetZ", this.offsetZ);
        out.put("tags", new ArrayList<>(this.tags));
        return out;
    }

    public CargoAffixDefinition inlineAffix(String affixId) {
        String key = affixId == null ? "" : affixId.trim();
        return key.isBlank() ? null : this.inlineAffixes.get(key);
    }

    private static String requiredString(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            throw new IllegalArgumentException("Missing required string field: " + key);
        }
        return json.get(key).getAsString();
    }

    private static String optionalString(JsonObject json, String key, String fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsString();
    }

    private static int optionalInt(JsonObject json, String key, int fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsInt();
    }

    private static double optionalDouble(JsonObject json, String key, double fallback) {
        if (json == null || !json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        return json.get(key).getAsDouble();
    }

    private static ResourceLocation parseId(String value, String field, ResourceLocation definitionId) {
        ResourceLocation parsed = ResourceLocation.tryParse(value);
        if (parsed == null) {
            throw new IllegalArgumentException("Invalid resource location for " + field + " in cargo definition " + definitionId + ": " + value);
        }
        return parsed;
    }

    private static List<String> parseStringList(JsonArray array) {
        List<String> out = new ArrayList<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            if (element != null && element.isJsonPrimitive()) {
                String value = element.getAsString().trim();
                if (!value.isBlank()) {
                    out.add(value);
                }
            }
        }
        return out;
    }

    private static List<String> parseAffixIds(JsonArray array) {
        List<String> out = new ArrayList<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            String id = parseAffixId(element);
            if (!id.isBlank() && !out.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    private static Map<String, CargoAffixDefinition> parseInlineAffixes(ResourceLocation definitionId, JsonArray array) {
        if (array == null) {
            return Map.of();
        }
        Map<String, CargoAffixDefinition> out = new LinkedHashMap<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                continue;
            }
            JsonObject json = element.getAsJsonObject();
            String idRaw = requiredString(json, "id");
            CargoAffixDefinition definition = parseInlineAffix(definitionId, idRaw, json);
            out.put(idRaw.trim(), definition);
            out.put(definition.id().toString(), definition);
        }
        return Collections.unmodifiableMap(out);
    }

    private static CargoAffixDefinition parseInlineAffix(ResourceLocation definitionId, String idRaw, JsonObject json) {
        String id = idRaw == null ? "" : idRaw.trim();
        if (id.isBlank()) {
            throw new IllegalArgumentException("Missing affix id in cargo definition " + definitionId);
        }

        if ("time_limit".equals(id) || "cargoverse:time_limit".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("time_limit_ticks", Math.max(20, optionalInt(json, "time_tick", optionalInt(json, "time_limit_ticks", 24000))));
            return new CargoAffixDefinition(
                ResourceLocation.fromNamespaceAndPath("cargoverse", "time_limit"),
                "affix.cargoverse.time_limit.name",
                "affix.cargoverse.time_limit.description",
                "time_limit",
                params
            );
        }

        if ("moisture_proof".equals(id) || "cargoverse:moisture_proof".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            return new CargoAffixDefinition(
                ResourceLocation.fromNamespaceAndPath("cargoverse", "moisture_proof"),
                "affix.cargoverse.moisture_proof.name",
                "affix.cargoverse.moisture_proof.description",
                "moisture_proof",
                params
            );
        }

        if ("cold_proof".equals(id) || "cargoverse:cold_proof".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            return new CargoAffixDefinition(
                ResourceLocation.fromNamespaceAndPath("cargoverse", "cold_proof"),
                "affix.cargoverse.cold_proof.name",
                "affix.cargoverse.cold_proof.description",
                "cold_proof",
                params
            );
        }

        if ("keep_upright".equals(id) || "cargoverse:keep_upright".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            params.addProperty("min_up_dot", Math.max(-1.0D, Math.min(1.0D, optionalDouble(json, "min_up_dot", 0.5D))));
            return new CargoAffixDefinition(
                ResourceLocation.fromNamespaceAndPath("cargoverse", "keep_upright"),
                "affix.cargoverse.keep_upright.name",
                "affix.cargoverse.keep_upright.description",
                "keep_upright",
                params
            );
        }

        if ("fragile".equals(id) || "cargoverse:fragile".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("speed_delta_threshold", Math.max(0.0D, optionalDouble(json, "speed_delta_threshold", optionalDouble(json, "delta_threshold", 3.0D))));
            params.addProperty("damage_amount", Math.max(0.0D, optionalDouble(json, "damage_amount", 5.0D)));
            return new CargoAffixDefinition(
                ResourceLocation.fromNamespaceAndPath("cargoverse", "fragile"),
                "affix.cargoverse.fragile.name",
                "affix.cargoverse.fragile.description",
                "fragile",
                params
            );
        }

        throw new IllegalArgumentException("Unknown inline affix id in cargo definition " + definitionId + ": " + id);
    }

    private static String parseAffixId(JsonElement element) {
        if (element == null) {
            return "";
        }
        if (element.isJsonPrimitive()) {
            return element.getAsString().trim();
        }
        if (element.isJsonObject()) {
            JsonObject json = element.getAsJsonObject();
            return json.has("id") && json.get("id").isJsonPrimitive() ? json.get("id").getAsString().trim() : "";
        }
        return "";
    }
}

