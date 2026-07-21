package cn.or15.vstrade.cargo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import cn.or15.vstrade.trade.CargoType;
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
    String cargoDescription,
    String cargoLevel,
    Map<String, CargoTypeVariant> cargoTypes,
    int baseBuyPrice,
    int baseSellPrice,
    String currencyId,
    int maxOwned,
    int maxIntegrity,
    List<String> tags
) {
    public static CargoDefinition fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation template = parseId(requiredString(json, "template"), "template", id);
        return new CargoDefinition(
            id,
            template,
            optionalString(json, "display_name", optionalString(json, "default_name", id.getPath())),
            optionalString(json, "cargo_description", ""),
            CargoLevel.normalize(optionalString(json, "cargo_level", optionalString(json, "level", CargoLevel.DEFAULT))),
            parseCargoTypes(id, json),
            Math.max(0, optionalInt(json, "base_buy_price", optionalInt(json, "base_price", 0))),
            Math.max(0, optionalInt(json, "base_sell_price", optionalInt(json, "buy_base_price", 0))),
            optionalString(json, "currency_id", optionalString(json, "payment_item_id", "")),
            Math.max(1, optionalInt(json, "max_owned", 1)),
            Math.max(1, optionalInt(json, "max_integrity", 100)),
            parseStringList(json.getAsJsonArray("tags"))
        );
    }

    public CargoTypeVariant variant(String cargoType) {
        CargoTypeVariant variant = this.cargoTypes.get(CargoType.normalize(cargoType));
        return variant == null ? this.cargoTypes.values().stream().findFirst().orElse(CargoTypeVariant.EMPTY) : variant;
    }

    public String cargoType() {
        return this.cargoTypes.keySet().stream().findFirst().orElse(CargoType.NONE.id());
    }

    public CargoAffixDefinition inlineAffix(String affixId) {
        String key = affixId == null ? "" : affixId.trim();
        if (key.isBlank()) return null;
        for (CargoTypeVariant variant : this.cargoTypes.values()) {
            CargoAffixDefinition definition = variant.inlineAffixes().get(key);
            if (definition != null) return definition;
        }
        return null;
    }

    public CargoAffixDefinition inlineAffix(String cargoType, String affixId) {
        String key = affixId == null ? "" : affixId.trim();
        return key.isBlank() ? null : variant(cargoType).inlineAffixes().get(key);
    }

    private static Map<String, CargoTypeVariant> parseCargoTypes(ResourceLocation definitionId, JsonObject json) {
        if (json == null || !json.has("cargo_type") || !json.get("cargo_type").isJsonObject()) {
            throw new IllegalArgumentException("Missing required cargo_type object in cargo definition " + definitionId);
        }
        Map<String, CargoTypeVariant> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("cargo_type").entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) continue;
            String cargoType = CargoType.normalize(entry.getKey());
            JsonObject variant = entry.getValue().getAsJsonObject();
            JsonArray affixes = variant.has("affixes") && variant.get("affixes").isJsonArray() ? variant.getAsJsonArray("affixes") : null;
            out.put(cargoType, new CargoTypeVariant(
                Math.max(1, optionalInt(variant, "weight", 1)),
                parseExtraMass(definitionId, cargoType, variant),
                Math.max(0, optionalInt(variant, "license_experience", 0)),
                Math.max(0, optionalInt(variant, "trade_point_experience", 10)),
                List.copyOf(parseAffixIds(affixes)),
                parseInlineAffixes(definitionId, affixes)
            ));
        }
        if (out.isEmpty()) throw new IllegalArgumentException("cargo_type must contain at least one variant in cargo definition " + definitionId);
        return Collections.unmodifiableMap(out);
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

    private static double parseExtraMass(ResourceLocation definitionId, String cargoType, JsonObject variant) {
        double value = optionalDouble(variant, "extra_mass", 0.0D);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("extra_mass must be finite for cargo type " + cargoType + " in " + definitionId);
        }
        int rounded = (int) Math.round(value);
        if (Math.abs(value - rounded) > 0.0001D || (rounded != 0 && rounded != 5 && rounded != 10 && rounded != 15 && rounded != 20 && rounded != 25)) {
            throw new IllegalArgumentException("extra_mass must be one of 0, 5, 10, 15, 20, 25 for cargo type " + cargoType + " in " + definitionId + ": " + value);
        }
        return rounded;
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
        for (int i = 0; i < Math.min(array.size(), CargoAffixHelper.MAX_AFFIXES); i++) {
            JsonElement element = array.get(i);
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
        for (int i = 0; i < Math.min(array.size(), CargoAffixHelper.MAX_AFFIXES); i++) {
            JsonElement element = array.get(i);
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

        if ("cold_chain".equals(id) || "cargoverse:cold_chain".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            return inlineDefinition("cold_chain", params);
        }

        if ("height_limit".equals(id) || "cargoverse:height_limit".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("height_threshold", optionalDouble(json, "height_threshold", 256.0D));
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            return inlineDefinition("height_limit", params);
        }

        if ("light_sensitive".equals(id) || "cargoverse:light_sensitive".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("light_threshold", Math.max(0, Math.min(15, optionalInt(json, "light_threshold", 7))));
            params.addProperty("damage_per_second", Math.max(0.0D, optionalDouble(json, "damage_per_second", 1.0D)));
            return inlineDefinition("light_sensitive", params);
        }

        if ("radioactive".equals(id) || "cargoverse:radioactive".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("radius", Math.max(2.0D, Math.min(16.0D, optionalDouble(json, "radius", 2.0D))));
            params.addProperty("effect_duration_ticks", Math.max(20, Math.min(12000, optionalInt(json, "effect_duration_ticks", 120))));
            params.addProperty("effect_amplifier", Math.max(0, Math.min(255, optionalInt(json, "effect_amplifier", 0))));
            JsonArray effectIds = new JsonArray();
            JsonArray configured = json.has("effect_ids") && json.get("effect_ids").isJsonArray() ? json.getAsJsonArray("effect_ids") : null;
            if (configured != null) {
                for (JsonElement element : configured) {
                    if (effectIds.size() >= 16) break;
                    if (element != null && element.isJsonPrimitive()) {
                        String effectId = element.getAsString().trim();
                        if (ResourceLocation.tryParse(effectId) != null) effectIds.add(effectId);
                    }
                }
            }
            params.add("effect_ids", effectIds);
            return inlineDefinition("radioactive", params);
        }

        if ("flammable".equals(id) || "cargoverse:flammable".equals(id)) {
            JsonObject params = new JsonObject();
            params.addProperty("ignition_temperature", range(optionalDouble(json, "ignition_temperature", 100.0D), 0.001D, 1_000_000.0D));
            params.addProperty("sunlight_threshold", Math.max(0, Math.min(15, optionalInt(json, "sunlight_threshold", 12))));
            params.addProperty("sunlight_heat_per_second", range(optionalDouble(json, "sunlight_heat_per_second", 1.0D), 0.0D, 100_000.0D));
            params.addProperty("hot_biome_temperature_threshold", range(optionalDouble(json, "hot_biome_temperature_threshold", 1.5D), -10.0D, 10.0D));
            params.addProperty("hot_biome_heat_per_second", range(optionalDouble(json, "hot_biome_heat_per_second", 1.0D), 0.0D, 100_000.0D));
            params.addProperty("cold_biome_temperature_threshold", range(optionalDouble(json, "cold_biome_temperature_threshold", 0.15D), -10.0D, 10.0D));
            params.addProperty("cold_biome_cooling_per_second", range(optionalDouble(json, "cold_biome_cooling_per_second", 1.0D), 0.0D, 100_000.0D));
            params.addProperty("shade_cooling_per_second", range(optionalDouble(json, "shade_cooling_per_second", 0.5D), 0.0D, 100_000.0D));
            params.addProperty("burning_damage_per_second", range(optionalDouble(json, "burning_damage_per_second", 2.0D), 0.0D, 100_000.0D));
            return inlineDefinition("flammable", params);
        }

        throw new IllegalArgumentException("Unknown inline affix id in cargo definition " + definitionId + ": " + id);
    }

    private static CargoAffixDefinition inlineDefinition(String id, JsonObject params) {
        return new CargoAffixDefinition(
            ResourceLocation.fromNamespaceAndPath("cargoverse", id),
            "affix.cargoverse." + id + ".name",
            "affix.cargoverse." + id + ".description",
            id,
            params
        );
    }

    private static double range(double value, double min, double max) {
        return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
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

    public record CargoTypeVariant(
        int weight,
        double extraMass,
        int licenseExperience,
        int tradePointExperience,
        List<String> affixes,
        Map<String, CargoAffixDefinition> inlineAffixes
    ) {
        public static final CargoTypeVariant EMPTY = new CargoTypeVariant(1, 0.0D, 0, 0, List.of(), Map.of());

        public CargoTypeVariant {
            weight = Math.max(1, weight);
            extraMass = Math.max(0.0D, extraMass);
            licenseExperience = Math.max(0, licenseExperience);
            tradePointExperience = Math.max(0, tradePointExperience);
            affixes = affixes == null ? List.of() : List.copyOf(affixes);
            inlineAffixes = inlineAffixes == null ? Map.of() : Map.copyOf(inlineAffixes);
        }
    }
}

