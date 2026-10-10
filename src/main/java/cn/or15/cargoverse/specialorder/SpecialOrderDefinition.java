package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Immutable data-pack template for one sealed special-order shipment. */
public record SpecialOrderDefinition(
    ResourceLocation id,
    String displayName,
    Shipment shipment,
    Destination destination,
    Difficulty difficulty,
    List<SpecialOrderConstraintSpec> constraints,
    Rewards rewards
) {
    public static final String DIRECTORY =
        "trade_points/trade_points_subfunctions/special_order_definitions";

    public SpecialOrderDefinition {
        displayName = safe(displayName);
        constraints = List.copyOf(constraints);
    }

    public static SpecialOrderDefinition fromJson(ResourceLocation id,
                                                   JsonObject json) {
        String context = "special order " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        rejectLegacyFields(json, context);
        JsonObject shipment = object(json, "shipment", context);
        CargoClass cargoClass = CargoClass.from(CargoDataJson.requiredString(
            shipment, "cargo_class", context));
        if (cargoClass == CargoClass.NONE) {
            throw new IllegalArgumentException("Unknown cargo_class in " + context);
        }
        Shipment parsedShipment = new Shipment(
            CargoDataJson.requiredResourceLocation(shipment, "template", context),
            CargoDataJson.requiredString(shipment, "container_display_name", context),
            CargoDataJson.requiredString(shipment, "cargo_display_name", context),
            cargoClass,
            CargoDataJson.requiredDouble(shipment, "total_mass", 0.0D,
                1_000_000_000.0D, context),
            CargoDataJson.requiredDouble(shipment, "initial_integrity", 0.000001D,
                1_000_000.0D, context));

        JsonObject destination = object(json, "destination", context);
        Set<ResourceLocation> destinationDefinitions = CargoDataJson.resourceLocationSet(
            destination, "trade_point_definitions", context);
        if (destinationDefinitions.isEmpty()) {
            throw new IllegalArgumentException(
                "destination.trade_point_definitions must not be empty in " + context);
        }
        double minimum = CargoDataJson.requiredDouble(destination, "min_distance",
            0.0D, 30_000_000.0D, context);
        double maximum = CargoDataJson.requiredDouble(destination, "max_distance",
            minimum, 30_000_000.0D, context);

        JsonObject difficulty = object(json, "difficulty", context);
        Difficulty parsedDifficulty = new Difficulty(
            CargoDataJson.requiredDouble(difficulty, "base", 0.0D,
                1_000_000.0D, context),
            CargoDataJson.requiredDouble(difficulty,
                "distance_per_1000_blocks", 0.0D, 1_000_000.0D, context));
        List<SpecialOrderConstraintSpec> parsedConstraints = constraints(json,
            context);
        double requiredIntegrity = parsedConstraints.stream()
            .filter(SpecialOrderConstraintSpec.MinimumIntegrity.class::isInstance)
            .map(SpecialOrderConstraintSpec.MinimumIntegrity.class::cast)
            .mapToDouble(SpecialOrderConstraintSpec.MinimumIntegrity::minimum)
            .max().orElse(0.0D);
        if (requiredIntegrity > parsedShipment.initialIntegrity()) {
            throw new IllegalArgumentException(
                "minimum_integrity cannot exceed shipment.initial_integrity in "
                    + context);
        }

        JsonObject rewards = object(json, "rewards", context);
        return new SpecialOrderDefinition(id,
            CargoDataJson.requiredString(json, "display_name", context),
            parsedShipment,
            new Destination(destinationDefinitions, minimum, maximum),
            parsedDifficulty,
            parsedConstraints,
            rewards(rewards, context));
    }

    public int timeLimitTicks(double distance) {
        return constraints.stream()
            .filter(SpecialOrderConstraintSpec.TimeLimit.class::isInstance)
            .map(SpecialOrderConstraintSpec.TimeLimit.class::cast)
            .findFirst().map(value -> value.resolve(distance)).orElse(0);
    }

    public double difficultyScore(double distance) {
        return difficulty.resolve(distance) + constraints.stream()
            .mapToDouble(SpecialOrderConstraintSpec::difficultyBonus).sum();
    }

    private static List<SpecialOrderConstraintSpec> constraints(JsonObject json,
                                                                 String context) {
        JsonArray rows = CargoDataJson.optionalArray(json, "constraints", context);
        if (rows.size() > 16) {
            throw new IllegalArgumentException("constraints exceeds 16 entries in "
                + context);
        }
        List<SpecialOrderConstraintSpec> result = new ArrayList<>();
        Set<ResourceLocation> types = new LinkedHashSet<>();
        for (JsonElement row : rows) {
            if (row == null || !row.isJsonObject()) {
                throw new IllegalArgumentException(
                    "constraints entries must be objects in " + context);
            }
            SpecialOrderConstraintSpec constraint =
                SpecialOrderConstraintSpec.fromJson(row.getAsJsonObject(), context);
            if (!types.add(constraint.type())) {
                throw new IllegalArgumentException("Duplicate special-order constraint "
                    + constraint.type() + " in " + context);
            }
            result.add(constraint);
        }
        return List.copyOf(result);
    }

    private static Rewards rewards(JsonObject json, String context) {
        int voidBytes = CargoDataJson.requiredInt(json, "void_bytes", 0,
            Integer.MAX_VALUE, context);
        int experience = CargoDataJson.requiredInt(json, "license_experience", 0,
            Integer.MAX_VALUE, context);
        int reputation = CargoDataJson.requiredInt(json,
            "manufacturer_reputation", 0, Integer.MAX_VALUE, context);
        List<ItemReward> items = new ArrayList<>();
        JsonArray itemRows = CargoDataJson.optionalArray(json, "items", context);
        if (itemRows.size() > 16) {
            throw new IllegalArgumentException("rewards.items exceeds 16 entries in "
                + context);
        }
        for (JsonElement row : itemRows) {
            if (row == null || !row.isJsonObject()) {
                throw new IllegalArgumentException(
                    "rewards.items entries must be objects in " + context);
            }
            JsonObject item = row.getAsJsonObject();
            items.add(new ItemReward(CargoDataJson.requiredResourceLocation(item,
                "item", context), CargoDataJson.requiredInt(item, "base_count", 1,
                2_304, context), optionalBoolean(item, "scale_with_difficulty",
                true, context)));
        }
        JsonArray curveRows = CargoDataJson.optionalArray(json, "reward_curve",
            context);
        List<RewardCurvePoint> curve = new ArrayList<>();
        for (JsonElement row : curveRows) {
            if (row == null || !row.isJsonObject()) {
                throw new IllegalArgumentException(
                    "rewards.reward_curve entries must be objects in " + context);
            }
            JsonObject point = row.getAsJsonObject();
            curve.add(new RewardCurvePoint(CargoDataJson.requiredDouble(point,
                "difficulty", 0.0D, 1_000_000.0D, context),
                CargoDataJson.requiredDouble(point, "multiplier", 0.0D,
                    1_000_000.0D, context)));
        }
        if (curve.isEmpty()) curve.add(new RewardCurvePoint(0.0D, 1.0D));
        curve.sort(Comparator.comparingDouble(RewardCurvePoint::difficulty));
        for (int index = 1; index < curve.size(); index++) {
            if (curve.get(index - 1).difficulty() == curve.get(index).difficulty()) {
                throw new IllegalArgumentException(
                    "rewards.reward_curve contains duplicate difficulty in "
                        + context);
            }
        }
        return new Rewards(voidBytes, experience, reputation, items, curve);
    }

    private static boolean optionalBoolean(JsonObject json, String field,
                                           boolean fallback, String context) {
        if (!json.has(field)) return fallback;
        JsonElement value = json.get(field);
        if (!(value instanceof JsonPrimitive primitive) || !primitive.isBoolean()) {
            throw new IllegalArgumentException(field + " must be a boolean in "
                + context);
        }
        return primitive.getAsBoolean();
    }

    private static JsonObject object(JsonObject json, String field,
                                     String context) {
        if (!json.has(field) || !json.get(field).isJsonObject()) {
            throw new IllegalArgumentException("Missing object field " + field
                + " in " + context);
        }
        return json.getAsJsonObject(field);
    }

    private static void rejectLegacyFields(JsonObject json, String context) {
        for (String field : List.of("cargo_good", "cargo_units", "capacity",
            "dispatch_points", "special_designs", "design_defects",
            "time_limit")) {
            if (json.has(field)) {
                throw new IllegalArgumentException("Removed special-order field "
                    + field + " in " + context);
            }
        }
        JsonObject shipment = CargoDataJson.optionalObject(json, "shipment", context);
        if (shipment.has("transport_affixes")) {
            throw new IllegalArgumentException("Removed special-order field "
                + "shipment.transport_affixes in " + context);
        }
    }

    public record Shipment(ResourceLocation template,
                           String containerDisplayName,
                           String cargoDisplayName,
                           CargoClass cargoClass,
                           double totalMass,
                           double initialIntegrity) {
        public Shipment {
            containerDisplayName = safe(containerDisplayName);
            cargoDisplayName = safe(cargoDisplayName);
        }
    }

    public record Destination(Set<ResourceLocation> tradePointDefinitions,
                              double minDistance, double maxDistance) {
        public Destination {
            tradePointDefinitions = Set.copyOf(tradePointDefinitions);
        }

        public boolean accepts(ResourceLocation definition, double distance) {
            return definition != null && tradePointDefinitions.contains(definition)
                && Double.isFinite(distance) && distance >= minDistance
                && distance <= maxDistance;
        }
    }

    public record Difficulty(double base, double distancePer1000Blocks) {
        public double resolve(double distance) {
            return base + Math.max(0.0D, distance) / 1000.0D
                * distancePer1000Blocks;
        }
    }

    public record Rewards(int voidBytes, int licenseExperience,
                          int manufacturerReputation,
                          List<ItemReward> items,
                          List<RewardCurvePoint> rewardCurve) {
        public Rewards {
            items = List.copyOf(items);
            rewardCurve = List.copyOf(rewardCurve);
        }

        public ResolvedRewards resolve(double difficulty) {
            double multiplier = multiplier(difficulty);
            List<ResolvedItemReward> resolvedItems = items.stream()
                .map(item -> new ResolvedItemReward(item.item(),
                    item.scaleWithDifficulty()
                        ? saturatedFloored(item.baseCount() * multiplier)
                        : item.baseCount()))
                .toList();
            return new ResolvedRewards(saturatedRounded(voidBytes * multiplier),
                saturatedRounded(licenseExperience * multiplier),
                saturatedRounded(manufacturerReputation * multiplier),
                resolvedItems);
        }

        public double multiplier(double difficulty) {
            if (rewardCurve.size() == 1) return rewardCurve.getFirst().multiplier();
            double value = Math.max(0.0D, difficulty);
            if (value <= rewardCurve.getFirst().difficulty()) {
                return rewardCurve.getFirst().multiplier();
            }
            if (value >= rewardCurve.getLast().difficulty()) {
                return rewardCurve.getLast().multiplier();
            }
            for (int index = 1; index < rewardCurve.size(); index++) {
                RewardCurvePoint upper = rewardCurve.get(index);
                if (value > upper.difficulty()) continue;
                RewardCurvePoint lower = rewardCurve.get(index - 1);
                double progress = (value - lower.difficulty())
                    / (upper.difficulty() - lower.difficulty());
                return lower.multiplier() + progress
                    * (upper.multiplier() - lower.multiplier());
            }
            return rewardCurve.getLast().multiplier();
        }
    }

    public record ItemReward(ResourceLocation item, int baseCount,
                             boolean scaleWithDifficulty) {
    }

    public record RewardCurvePoint(double difficulty, double multiplier) {
    }

    public record ResolvedRewards(int voidBytes, int licenseExperience,
                                  int manufacturerReputation,
                                  List<ResolvedItemReward> items) {
        public ResolvedRewards {
            items = List.copyOf(items);
        }
    }

    public record ResolvedItemReward(ResourceLocation item, int count) {
    }

    private static int saturatedRounded(double value) {
        if (!Double.isFinite(value) || value >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) Math.max(0L, Math.round(value));
    }

    private static int saturatedFloored(double value) {
        if (!Double.isFinite(value) || value >= 2_304.0D) {
            return 2_304;
        }
        return (int) Math.max(1L, (long) Math.floor(value));
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
