package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public record ManufacturerDefinition(
    ResourceLocation id,
    int schemaVersion,
    String code,
    CargoDataText displayName,
    CargoDataText description,
    ResourceLocation starterContainer,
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
        if (json.has("container_traits")) {
            throw new IllegalArgumentException("Removed manufacturer field container_traits in "
                + context + "; define empty_mass, abilities, and "
                + "cargo_class_capacity_modifiers on cargo container definitions");
        }
        return new ManufacturerDefinition(
            id,
            CargoDataJson.SCHEMA_VERSION,
            code,
            CargoDataJson.requiredText(json, "display_name", context),
            CargoDataJson.optionalText(json, "description", context),
            json.has("starter_container")
                ? CargoDataJson.requiredResourceLocation(json, "starter_container", context) : null,
            Reputation.fromJson(CargoDataJson.optionalObject(json, "reputation", context), context)
        );
    }

    public record Reputation(List<ReputationLevel> levels) {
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
            return new Reputation(levels);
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
}
