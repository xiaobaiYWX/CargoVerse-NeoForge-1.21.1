package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public record ManufacturerDefinition(
    ResourceLocation id,
    int schemaVersion,
    String code,
    CargoDataText displayName,
    CargoDataText description,
    ContainerTraits containerTraits,
    Reputation reputation
) {
    private static final Pattern CODE_PATTERN = Pattern.compile("[A-Z0-9]{2,8}");

    public static ManufacturerDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "manufacturer " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        String code = CargoDataJson.requiredString(json, "code", context);
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new IllegalArgumentException("code must match [A-Z0-9]{2,8} in " + context);
        }
        return new ManufacturerDefinition(
            id,
            CargoDataJson.SCHEMA_VERSION,
            code,
            CargoDataJson.requiredText(json, "display_name", context),
            CargoDataJson.optionalText(json, "description", context),
            ContainerTraits.fromJson(CargoDataJson.optionalObject(json, "container_traits", context), context),
            Reputation.fromJson(CargoDataJson.optionalObject(json, "reputation", context), context)
        );
    }

    public record ContainerTraits(
        double capacityMultiplier,
        double emptyMassMultiplier,
        double durabilityMultiplier,
        Map<ResourceLocation, CargoModifier> cargoModifiers,
        Set<ResourceLocation> specialDesigns,
        List<CargoAffixSpec> designDefects
    ) {
        public ContainerTraits {
            cargoModifiers = Map.copyOf(cargoModifiers);
            specialDesigns = Set.copyOf(specialDesigns);
            designDefects = List.copyOf(designDefects);
        }

        static ContainerTraits fromJson(JsonObject json, String parentContext) {
            String context = parentContext + ".container_traits";
            if (json.has("value_multiplier")) {
                throw new IllegalArgumentException("Removed manufacturer field value_multiplier in "
                    + context + "; manufacturing price belongs to recipe currency_cost");
            }
            Map<ResourceLocation, CargoModifier> cargoModifiers = new LinkedHashMap<>();
            JsonObject modifierJson = CargoDataJson.optionalObject(json, "cargo_modifiers", context);
            for (Map.Entry<String, JsonElement> entry : modifierJson.entrySet()) {
                ResourceLocation cargoId = ResourceLocation.tryParse(entry.getKey());
                if (cargoId == null || !entry.getValue().isJsonObject() || cargoModifiers.containsKey(cargoId)) {
                    throw new IllegalArgumentException("Invalid cargo modifier " + entry.getKey() + " in " + context);
                }
                cargoModifiers.put(cargoId, CargoModifier.fromJson(entry.getValue().getAsJsonObject(), context + "." + cargoId));
            }
            Set<ResourceLocation> specialDesigns = CargoDataJson.resourceLocationSet(json, "special_designs", context);
            specialDesigns.forEach(affix -> CargoAffixSpec.requireSupported(affix, context));
            return new ContainerTraits(
                CargoDataJson.optionalMultiplier(json, "capacity_multiplier", context),
                CargoDataJson.optionalMultiplier(json, "empty_mass_multiplier", context),
                CargoDataJson.optionalMultiplier(json, "durability_multiplier", context),
                cargoModifiers,
                specialDesigns,
                CargoDataJson.affixSpecs(json, "design_defects", context)
            );
        }
    }

    public record CargoModifier(double capacityMultiplier) {
        static CargoModifier fromJson(JsonObject json, String context) {
            return new CargoModifier(CargoDataJson.optionalMultiplier(json, "capacity_multiplier", context));
        }
    }

    public record Reputation(List<ReputationTier> tiers) {
        public Reputation {
            tiers = List.copyOf(tiers);
        }

        static Reputation fromJson(JsonObject json, String context) {
            List<ReputationTier> tiers = new ArrayList<>();
            Set<String> ids = new LinkedHashSet<>();
            int previous = Integer.MIN_VALUE;
            int index = 0;
            for (JsonElement element : CargoDataJson.optionalArray(json, "tiers", context + ".reputation")) {
                if (element == null || !element.isJsonObject()) {
                    throw new IllegalArgumentException("reputation.tiers entries must be objects in " + context);
                }
                JsonObject tierJson = element.getAsJsonObject();
                String tierContext = context + ".reputation.tiers[" + index++ + "]";
                String id = CargoDataJson.requiredString(tierJson, "id", tierContext);
                int minimum = CargoDataJson.requiredInt(tierJson, "min_reputation", Integer.MIN_VALUE, Integer.MAX_VALUE, tierContext);
                if (!ids.add(id) || (!tiers.isEmpty() && minimum <= previous)) {
                    throw new IllegalArgumentException("Reputation tier IDs must be unique and thresholds strictly increasing in " + context);
                }
                tiers.add(new ReputationTier(id, minimum));
                previous = minimum;
            }
            return new Reputation(tiers);
        }
    }

    public record ReputationTier(String id, int minReputation) {
    }
}
