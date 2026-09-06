package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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

    public record Reputation(
        List<ReputationLevel> levels,
        TradeContribution tradeContribution,
        SignedCourierBonus signedCourierBonus
    ) {
        public Reputation {
            levels = List.copyOf(levels);
        }

        static Reputation fromJson(JsonObject json, String context) {
            if (json.has("tiers")) {
                throw new IllegalArgumentException("Removed manufacturer field reputation.tiers in "
                    + context + "; use reputation.levels");
            }
            List<ReputationLevel> levels = new ArrayList<>();
            double previous = -1.0D;
            int index = 0;
            for (JsonElement element : CargoDataJson.optionalArray(json, "levels", context + ".reputation")) {
                if (element == null || !element.isJsonObject()) {
                    throw new IllegalArgumentException("reputation.levels entries must be objects in " + context);
                }
                JsonObject levelJson = element.getAsJsonObject();
                String levelContext = context + ".reputation.levels[" + index + "]";
                int level = CargoDataJson.requiredInt(levelJson, "level", 0, 1000, levelContext);
                double requiredPoints = CargoDataJson.requiredDouble(levelJson,
                    "required_points", 0.0D, 1.0E15D, levelContext);
                if (level != index || (index == 0 && requiredPoints != 0.0D)
                    || (index > 0 && requiredPoints <= previous)) {
                    throw new IllegalArgumentException("Reputation levels must start at level 0/0 points, be contiguous, and use strictly increasing thresholds in "
                        + context);
                }
                levels.add(new ReputationLevel(level, requiredPoints,
                    CargoDataJson.requiredText(levelJson, "display_name", levelContext)));
                previous = requiredPoints;
                index++;
            }
            if (levels.isEmpty()) {
                throw new IllegalArgumentException("reputation.levels must contain at least level 0 in " + context);
            }
            return new Reputation(levels,
                TradeContribution.fromJson(CargoDataJson.optionalObject(json,
                    "trade_contribution", context + ".reputation"), context),
                SignedCourierBonus.fromJson(CargoDataJson.optionalObject(json,
                    "signed_courier_bonus", context + ".reputation"), context));
        }

        public ReputationLevel levelFor(double points) {
            if (levels.isEmpty()) return null;
            ReputationLevel result = levels.getFirst();
            for (ReputationLevel level : levels) {
                if (points < level.requiredPoints()) break;
                result = level;
            }
            return result;
        }
    }

    public record ReputationLevel(int level, double requiredPoints,
                                  CargoDataText displayName) {
    }

    public record TradeContribution(double valuePerPoint,
                                    List<SupplyPreference> supplyPreferences) {
        public TradeContribution {
            supplyPreferences = List.copyOf(supplyPreferences);
        }

        static TradeContribution fromJson(JsonObject json, String context) {
            String fieldContext = context + ".reputation.trade_contribution";
            if (json.entrySet().isEmpty()) {
                throw new IllegalArgumentException("Missing reputation.trade_contribution in " + context);
            }
            double valuePerPoint = CargoDataJson.requiredDouble(json,
                "value_per_point", Double.MIN_NORMAL, 1.0E15D, fieldContext);
            List<SupplyPreference> preferences = new ArrayList<>();
            int index = 0;
            for (JsonElement element : CargoDataJson.optionalArray(json,
                "supply_preferences", fieldContext)) {
                if (element == null || !element.isJsonObject()) {
                    throw new IllegalArgumentException("supply_preferences entries must be objects in " + fieldContext);
                }
                preferences.add(SupplyPreference.fromJson(element.getAsJsonObject(),
                    fieldContext + "[" + index++ + "]"));
            }
            return new TradeContribution(valuePerPoint, preferences);
        }

        public double priorityFor(Set<String> cargoTags) {
            if (cargoTags == null || cargoTags.isEmpty()) return 1.0D;
            return supplyPreferences.stream()
                .filter(preference -> preference.matches(cargoTags))
                .mapToDouble(SupplyPreference::priority)
                .max().orElse(1.0D);
        }

        public double reputationFor(int cargoAmount, int cargoBaseValue,
                                    Set<String> cargoTags) {
            if (valuePerPoint <= 0.0D || cargoAmount <= 0
                || cargoBaseValue <= 0) return 0.0D;
            double result = cargoAmount * (double) cargoBaseValue
                / valuePerPoint * priorityFor(cargoTags);
            return Double.isFinite(result) ? Math.max(0.0D, result) : 0.0D;
        }
    }

    public record SupplyPreference(MatchMode matchMode, Set<String> tags,
                                   double priority) {
        public SupplyPreference {
            tags = Set.copyOf(tags);
        }

        static SupplyPreference fromJson(JsonObject json, String context) {
            MatchMode mode;
            try {
                mode = MatchMode.valueOf(CargoDataJson.requiredString(json,
                    "match_mode", context).toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("match_mode must be any or all in "
                    + context, exception);
            }
            Set<String> tags = CargoDataJson.stringSet(json, "tags", context);
            if (tags.isEmpty()) {
                throw new IllegalArgumentException("tags must not be empty in " + context);
            }
            return new SupplyPreference(mode, tags,
                CargoDataJson.requiredDouble(json, "priority",
                    Double.MIN_NORMAL, CargoDataJson.MAX_MULTIPLIER, context));
        }

        boolean matches(Set<String> cargoTags) {
            return matchMode == MatchMode.ALL ? cargoTags.containsAll(tags)
                : tags.stream().anyMatch(cargoTags::contains);
        }
    }

    public enum MatchMode {
        ANY,
        ALL
    }

    public record SignedCourierBonus(double buyPriceModifier,
                                     double sellPriceModifier) {
        static SignedCourierBonus fromJson(JsonObject json, String context) {
            String fieldContext = context + ".reputation.signed_courier_bonus";
            if (json.entrySet().isEmpty()) {
                throw new IllegalArgumentException("Missing reputation.signed_courier_bonus in " + context);
            }
            return new SignedCourierBonus(
                CargoDataJson.requiredDouble(json, "buy_price_modifier", 0.0D,
                    CargoDataJson.MAX_MULTIPLIER, fieldContext),
                CargoDataJson.requiredDouble(json, "sell_price_modifier", 0.0D,
                    CargoDataJson.MAX_MULTIPLIER, fieldContext));
        }
    }
}
