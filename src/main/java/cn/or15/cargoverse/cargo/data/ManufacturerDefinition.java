package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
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
        double emptyMassMultiplier,
        Set<ResourceLocation> specialDesigns,
        List<CargoAffixSpec> designDefects
    ) {
        public ContainerTraits {
            specialDesigns = Set.copyOf(specialDesigns);
            designDefects = List.copyOf(designDefects);
        }

        static ContainerTraits fromJson(JsonObject json, String parentContext) {
            String context = parentContext + ".container_traits";
            if (json.has("value_multiplier")) {
                throw new IllegalArgumentException("Removed manufacturer field value_multiplier in "
                    + context + "; manufacturing price belongs to recipe currency_cost");
            }
            if (json.has("durability_multiplier")) {
                throw new IllegalArgumentException("Removed manufacturer field durability_multiplier in "
                    + context + "; cargo containers no longer have durability");
            }
            if (json.has("capacity_multiplier") || json.has("cargo_modifiers")) {
                throw new IllegalArgumentException("Removed manufacturer capacity fields in " + context
                    + "; move base capacity and cargo_class_capacity_modifiers to cargo container definitions");
            }
            Set<ResourceLocation> specialDesigns = CargoDataJson.resourceLocationSet(json, "special_designs", context);
            specialDesigns.forEach(affix -> CargoAffixSpec.requireSupported(affix, context));
            return new ContainerTraits(
                CargoDataJson.optionalMultiplier(json, "empty_mass_multiplier", context),
                specialDesigns,
                CargoDataJson.affixSpecs(json, "design_defects", context)
            );
        }
    }

    public record Reputation(
        List<ReputationLevel> levels,
        TradeContribution tradeContribution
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
            double previousBuy = Double.POSITIVE_INFINITY;
            double previousSell = 0.0D;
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
                double buyPriceModifier = CargoDataJson.requiredDouble(levelJson,
                    "buy_price_modifier", Double.MIN_NORMAL, CargoDataJson.MAX_MULTIPLIER,
                    levelContext);
                double sellPriceModifier = CargoDataJson.requiredDouble(levelJson,
                    "sell_price_modifier", Double.MIN_NORMAL, CargoDataJson.MAX_MULTIPLIER,
                    levelContext);
                if (index > 0 && (buyPriceModifier > previousBuy
                    || sellPriceModifier < previousSell
                    || (buyPriceModifier == previousBuy
                    && sellPriceModifier == previousSell))) {
                    throw new IllegalArgumentException("Higher reputation levels must improve at least one price modifier without worsening either modifier in "
                        + context);
                }
                levels.add(new ReputationLevel(level, requiredPoints,
                    CargoDataJson.requiredText(levelJson, "display_name", levelContext),
                    buyPriceModifier, sellPriceModifier));
                previous = requiredPoints;
                previousBuy = buyPriceModifier;
                previousSell = sellPriceModifier;
                index++;
            }
            if (levels.isEmpty()) {
                throw new IllegalArgumentException("reputation.levels must contain at least level 0 in " + context);
            }
            if (json.has("signed_courier_bonus")) {
                throw new IllegalArgumentException("Removed reputation.signed_courier_bonus in "
                    + context + "; define price modifiers on each reputation level");
            }
            return new Reputation(levels,
                TradeContribution.fromJson(CargoDataJson.optionalObject(json,
                    "trade_contribution", context + ".reputation"), context));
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
                                  CargoDataText displayName,
                                  double buyPriceModifier,
                                  double sellPriceModifier) {
    }

    public record TradeContribution(double valuePerPoint,
                                    Map<CargoClass, Double> cargoClassPreferences) {
        public TradeContribution {
            cargoClassPreferences = Map.copyOf(cargoClassPreferences);
        }

        static TradeContribution fromJson(JsonObject json, String context) {
            String fieldContext = context + ".reputation.trade_contribution";
            if (json.entrySet().isEmpty()) {
                throw new IllegalArgumentException("Missing reputation.trade_contribution in " + context);
            }
            double valuePerPoint = CargoDataJson.requiredDouble(json,
                "value_per_point", Double.MIN_NORMAL, 1.0E15D, fieldContext);
            if (json.has("supply_preferences")) {
                throw new IllegalArgumentException("Removed supply_preferences in "
                    + fieldContext + "; use cargo_class_preferences");
            }
            Map<CargoClass, Double> preferences = cargoClassMultipliers(
                CargoDataJson.optionalObject(json, "cargo_class_preferences", fieldContext),
                fieldContext + ".cargo_class_preferences");
            return new TradeContribution(valuePerPoint, preferences);
        }

        public double priorityFor(CargoClass cargoClass) {
            return cargoClass == null ? 1.0D
                : cargoClassPreferences.getOrDefault(cargoClass, 1.0D);
        }

        public double reputationFor(int cargoAmount, int cargoBaseValue,
                                    CargoClass cargoClass) {
            if (valuePerPoint <= 0.0D || cargoAmount <= 0
                || cargoBaseValue <= 0) return 0.0D;
            double result = cargoAmount * (double) cargoBaseValue
                / valuePerPoint * priorityFor(cargoClass);
            return Double.isFinite(result) ? Math.max(0.0D, result) : 0.0D;
        }
    }

    private static Map<CargoClass, Double> cargoClassMultipliers(JsonObject json,
                                                                 String context) {
        Map<CargoClass, Double> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            CargoClass cargoClass = CargoClass.from(entry.getKey());
            if (cargoClass == CargoClass.NONE) {
                throw new IllegalArgumentException("Unknown or unsupported cargo class "
                    + entry.getKey() + " in " + context);
            }
            if (!entry.getValue().isJsonPrimitive()
                || !entry.getValue().getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("Cargo class multiplier for "
                    + entry.getKey() + " must be a number in " + context);
            }
            double multiplier = entry.getValue().getAsDouble();
            if (!Double.isFinite(multiplier) || multiplier <= 0.0D
                || multiplier > CargoDataJson.MAX_MULTIPLIER) {
                throw new IllegalArgumentException("Cargo class multiplier for "
                    + entry.getKey() + " must be finite and in (0, "
                    + CargoDataJson.MAX_MULTIPLIER + "] in " + context);
            }
            result.put(cargoClass, multiplier);
        }
        return Map.copyOf(result);
    }
}
