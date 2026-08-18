package cn.or15.cargoverse.cargo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import cn.or15.cargoverse.trade.CargoType;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record CargoDefinition(
    ResourceLocation id,
    ResourceLocation template,
    String displayName,
    String cargoDescription,
    String cargoLevel,
    Map<String, CargoTypeVariant> cargoTypes,
    String currencyId,
    int maxOwned,
    int maxIntegrity,
    List<String> blockedAffixes,
    List<String> baseAffixes,
    List<String> tags
) {
    public static CargoDefinition fromJson(ResourceLocation id, JsonObject json) {
        return fromJson(id, json, CargoValueConstantsReloadListener.INSTANCE.get());
    }

    static CargoDefinition fromJson(ResourceLocation id, JsonObject json, CargoValueConstants constants) {
        ResourceLocation template = parseId(requiredString(json, "template"), "template", id);
        String cargoLevel = CargoLevel.normalize(optionalString(json, "cargo_level", optionalString(json, "level", CargoLevel.DEFAULT)));
        if (json.has("blocked_affixes") && !json.get("blocked_affixes").isJsonArray()) {
            throw new IllegalArgumentException("blocked_affixes must be an array in cargo definition " + id);
        }
        if (json.has("base_affixes") && !json.get("base_affixes").isJsonArray()) {
            throw new IllegalArgumentException("base_affixes must be an array in cargo definition " + id);
        }
        List<String> blockedAffixes = parseBlockedAffixes(json.getAsJsonArray("blocked_affixes"));
        ResolvedAffixes baseAffixes = parseBaseAffixes(id, json.getAsJsonArray("base_affixes"));
        return new CargoDefinition(
            id,
            template,
            optionalString(json, "display_name", optionalString(json, "default_name", id.getPath())),
            optionalString(json, "cargo_description", ""),
            cargoLevel,
            parseCargoTypes(id, template, cargoLevel, json, Set.copyOf(blockedAffixes), baseAffixes, constants),
            optionalString(json, "currency_id", optionalString(json, "payment_item_id", "")),
            Math.max(1, optionalInt(json, "max_owned", 1)),
            Math.max(1, optionalInt(json, "max_integrity", 100)),
            blockedAffixes,
            baseAffixes.ids(),
            parseStringList(json.getAsJsonArray("tags"))
        );
    }

    public CargoTypeVariant variant(String cargoType) {
        CargoTypeVariant variant = this.cargoTypes.get(CargoType.normalize(cargoType));
        return variant == null ? this.cargoTypes.values().stream().findFirst().orElse(CargoTypeVariant.EMPTY) : variant;
    }

    public int cargoUnits(String cargoType) {
        return variant(cargoType).cargoUnits();
    }

    public ResourceLocation template(String cargoType) {
        return variant(cargoType).template();
    }

    public String cargoType() {
        return this.cargoTypes.keySet().stream().findFirst().orElse(CargoType.NONE.id());
    }

    public CargoAffixDefinition affixDefinition(String affixId) {
        String key = affixId == null ? "" : affixId.trim();
        if (key.isBlank()) return null;
        for (CargoTypeVariant variant : this.cargoTypes.values()) {
            CargoAffixDefinition definition = variant.affixDefinitions().get(key);
            if (definition != null) return definition;
        }
        return null;
    }

    public CargoAffixDefinition affixDefinition(String cargoType, String affixId) {
        String key = affixId == null ? "" : affixId.trim();
        return key.isBlank() ? null : variant(cargoType).affixDefinitions().get(key);
    }

    private static Map<String, CargoTypeVariant> parseCargoTypes(ResourceLocation definitionId,
                                                                  ResourceLocation defaultTemplate,
                                                                  String cargoLevel, JsonObject json,
                                                                  Set<String> blockedAffixes,
                                                                  ResolvedAffixes baseAffixes,
                                                                  CargoValueConstants constants) {
        if (json == null || !json.has("cargo_type") || !json.get("cargo_type").isJsonObject()) {
            throw new IllegalArgumentException("Missing required cargo_type object in cargo definition " + definitionId);
        }
        Map<String, CargoTypeVariant> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("cargo_type").entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) continue;
            String cargoType = CargoType.normalize(entry.getKey());
            JsonObject variant = entry.getValue().getAsJsonObject();
            if (variant.has("affixes")) {
                throw new IllegalArgumentException("cargo_type." + cargoType + ".affixes is no longer supported in "
                    + definitionId + "; define initial affixes in cargo_value_constants.default.cargo_type_affixes"
                    + " and use root blocked_affixes for container capabilities");
            }
            ResolvedAffixes resolvedAffixes = resolveAffixes(
                definitionId, cargoType, blockedAffixes, baseAffixes, constants
            );
            out.put(cargoType, new CargoTypeVariant(
                cargoType,
                cargoLevel,
                parseOptionalTemplate(variant, defaultTemplate, definitionId, cargoType),
                Math.max(1, optionalInt(variant, "weight", 1)),
                parseModifier(definitionId, cargoType, variant, "mass_modifier"),
                parseModifier(definitionId, cargoType, variant, "cargo_units_modifier"),
                parseModifier(definitionId, cargoType, variant, "price_modifier"),
                parseModifier(definitionId, cargoType, variant, "license_modifier"),
                parseModifier(definitionId, cargoType, variant, "prosperity_modifier"),
                resolvedAffixes.ids(),
                resolvedAffixes.definitions()
            ));
        }
        if (out.isEmpty()) throw new IllegalArgumentException("cargo_type must contain at least one variant in cargo definition " + definitionId);
        return Collections.unmodifiableMap(out);
    }

    private static ResourceLocation parseOptionalTemplate(JsonObject variant, ResourceLocation fallback,
                                                          ResourceLocation definitionId, String cargoType) {
        if (!variant.has("template")) return fallback;
        if (!variant.get("template").isJsonPrimitive()) {
            throw new IllegalArgumentException("template must be a string for cargo type " + cargoType
                + " in " + definitionId);
        }
        return parseId(variant.get("template").getAsString(), "cargo_type." + cargoType + ".template", definitionId);
    }

    static String requiredString(JsonObject json, String key) {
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

    private static double parseModifier(ResourceLocation definitionId, String cargoType, JsonObject variant, String field) {
        double value = optionalDouble(variant, field, 1.0D);
        if (!Double.isFinite(value) || value < 0.0D || value > 1_000.0D) {
            throw new IllegalArgumentException(field + " must be finite and in [0, 1000] for cargo type " + cargoType + " in " + definitionId + ": " + value);
        }
        return value;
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

    private static List<String> parseBlockedAffixes(JsonArray array) {
        if (array == null) return List.of();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonPrimitive()) {
                throw new IllegalArgumentException("blocked_affixes entries must be strings");
            }
            String id = normalizeAffixKey(element.getAsString());
            if (!id.isBlank()) out.add(id);
        }
        return List.copyOf(out);
    }

    private static ResolvedAffixes parseBaseAffixes(ResourceLocation definitionId, JsonArray array) {
        if (array == null) return new ResolvedAffixes(List.of(), Map.of());
        if (array.size() > CargoAffixHelper.MAX_AFFIXES) {
            throw new IllegalArgumentException("base_affixes exceeds the maximum of "
                + CargoAffixHelper.MAX_AFFIXES + " in cargo definition " + definitionId);
        }
        List<String> ids = new ArrayList<>();
        Map<String, CargoAffixDefinition> definitions = new LinkedHashMap<>();
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException("Every base_affixes entry must be an object in cargo definition "
                    + definitionId);
            }
            JsonObject affixJson = element.getAsJsonObject();
            String rawId = requiredString(affixJson, "id");
            CargoAffixDefinition definition = parseAffixDefinition(definitionId, rawId, affixJson);
            String id = definition.id().getPath();
            if (ids.contains(id)) {
                throw new IllegalArgumentException("Duplicate base affix " + id + " in cargo definition "
                    + definitionId);
            }
            ids.add(id);
            definitions.put(id, definition);
            definitions.put(definition.id().toString(), definition);
        }
        return new ResolvedAffixes(List.copyOf(ids), Collections.unmodifiableMap(definitions));
    }

    private static ResolvedAffixes resolveAffixes(ResourceLocation definitionId, String cargoType,
                                                  Set<String> blockedAffixes, ResolvedAffixes baseAffixes,
                                                  CargoValueConstants constants) {
        List<String> ids = new ArrayList<>();
        Map<String, CargoAffixDefinition> definitions = new LinkedHashMap<>();
        for (CargoAffixDefinition definition : constants.cargoTypeAffixes(cargoType)) {
            String id = definition.id().getPath();
            if (blockedAffixes.contains(normalizeAffixKey(id))) continue;
            ids.add(id);
            definitions.put(id, definition);
            definitions.put(definition.id().toString(), definition);
        }
        for (String id : baseAffixes.ids()) {
            CargoAffixDefinition definition = baseAffixes.definitions().get(id);
            if (!ids.contains(id)) ids.add(id);
            definitions.put(id, definition);
            definitions.put(definition.id().toString(), definition);
        }
        if (ids.size() > CargoAffixHelper.MAX_AFFIXES) {
            throw new IllegalArgumentException("Final affix count for cargo type " + cargoType + " exceeds the maximum of "
                + CargoAffixHelper.MAX_AFFIXES + " in cargo definition " + definitionId);
        }
        return new ResolvedAffixes(List.copyOf(ids), Collections.unmodifiableMap(definitions));
    }

    private static String normalizeAffixKey(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isBlank()) return "";
        if (!value.contains(":")) return value;
        ResourceLocation parsed = ResourceLocation.tryParse(value);
        if (parsed == null) return value;
        return "cargoverse".equals(parsed.getNamespace()) ? parsed.getPath() : parsed.toString();
    }

    private record ResolvedAffixes(List<String> ids, Map<String, CargoAffixDefinition> definitions) {}

    static CargoAffixDefinition parseAffixDefinition(ResourceLocation definitionId, String idRaw, JsonObject json) {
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

    public record CargoTypeVariant(
        String cargoType,
        String cargoLevel,
        ResourceLocation template,
        int weight,
        double massModifier,
        double cargoUnitsModifier,
        double priceModifier,
        double licenseModifier,
        double prosperityModifier,
        List<String> affixes,
        Map<String, CargoAffixDefinition> affixDefinitions
    ) {
        public static final CargoTypeVariant EMPTY = new CargoTypeVariant(
            CargoType.NONE.id(), CargoLevel.DEFAULT, null, 1,
            1.0D, 1.0D, 1.0D, 1.0D, 1.0D, List.of(), Map.of()
        );

        public CargoTypeVariant {
            cargoType = CargoType.normalize(cargoType);
            cargoLevel = CargoLevel.normalize(cargoLevel);
            weight = Math.max(1, weight);
            massModifier = clampModifier(massModifier);
            cargoUnitsModifier = clampModifier(cargoUnitsModifier);
            priceModifier = clampModifier(priceModifier);
            licenseModifier = clampModifier(licenseModifier);
            prosperityModifier = clampModifier(prosperityModifier);
            affixes = affixes == null ? List.of() : List.copyOf(affixes);
            affixDefinitions = affixDefinitions == null ? Map.of() : Map.copyOf(affixDefinitions);
        }

        public double mass() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return Math.min(1_000_000.0D, constants.cargoType(this.cargoType).baseMass()
                * constants.cargoLevel(this.cargoLevel).massMultiplier() * this.massModifier);
        }

        public int cargoUnits() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return boundedRound(constants.cargoLevel(this.cargoLevel).cargoUnits() * this.cargoUnitsModifier);
        }

        public int baseBuyPrice() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return boundedRound(constants.cargoType(this.cargoType).baseBuyPrice()
                * constants.cargoLevel(this.cargoLevel).priceMultiplier() * this.priceModifier);
        }

        public int baseSellPrice() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return boundedRound(constants.cargoType(this.cargoType).baseSellPrice()
                * constants.cargoLevel(this.cargoLevel).priceMultiplier() * this.priceModifier);
        }

        public int licenseExperience() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return boundedRound(constants.cargoType(this.cargoType).licenseExperience()
                * constants.cargoLevel(this.cargoLevel).licenseMultiplier() * this.licenseModifier);
        }

        public int tradePointExperience() {
            CargoValueConstants constants = CargoValueConstantsReloadListener.INSTANCE.get();
            return boundedRound(constants.cargoType(this.cargoType).tradePointExperience()
                * constants.cargoLevel(this.cargoLevel).prosperityMultiplier() * this.prosperityModifier);
        }

        private static double clampModifier(double value) {
            return Double.isFinite(value) ? Math.max(0.0D, Math.min(1_000.0D, value)) : 1.0D;
        }

        private static int boundedRound(double value) {
            if (!Double.isFinite(value) || value <= 0.0D) return 0;
            return (int) Math.min(Integer.MAX_VALUE, Math.round(value));
        }
    }
}

