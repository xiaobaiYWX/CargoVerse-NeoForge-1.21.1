package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.CargoLevel;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Data-driven rules shared by every player assigned to this profile. */
public record PlayerProfileDefinition(
    ResourceLocation id,
    int schemaVersion,
    String displayName,
    RadarChart radarChart,
    License license,
    CargoContainerPoints cargoContainerPoints
) {
    public static final ResourceLocation DEFAULT_ID =
        ResourceLocation.fromNamespaceAndPath("cargoverse", "default");
    public static final List<String> STANDARD_LEVELS = List.of("S", "M", "L", "X", "XL");
    public static final PlayerProfileDefinition DEFAULT = new PlayerProfileDefinition(
        DEFAULT_ID, 1, "默认玩家档案",
        new RadarChart(50.0D, 5000.0D, 21600.0D, 500.0D, 0.1D),
        new License("S", List.of(
            new LicenseLevel("S", 0), new LicenseLevel("M", 120),
            new LicenseLevel("L", 420), new LicenseLevel("X", 900),
            new LicenseLevel("XL", 1800))),
        new CargoContainerPoints(Map.of("S", 4, "M", 8, "L", 12, "X", 18, "XL", 24)));

    public static PlayerProfileDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "player profile " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        RadarChart radar = RadarChart.fromJson(requiredObject(json, "radar_chart", context), context);
        License license = License.fromJson(requiredObject(json, "license", context), context);
        CargoContainerPoints points = CargoContainerPoints.fromJson(
            requiredObject(json, "cargo_container_points", context), context);
        return new PlayerProfileDefinition(id, 1,
            CargoDataJson.requiredString(json, "display_name", context), radar, license, points);
    }

    public record RadarChart(
        double shippingCountK,
        double earnedAmountK,
        double carrierTimeKSeconds,
        double totalWeightK,
        double integrityScoreStep
    ) {
        private static RadarChart fromJson(JsonObject json, String parentContext) {
            String context = "radar_chart in " + parentContext;
            return new RadarChart(
                CargoDataJson.requiredDouble(json, "shipping_count_k", Double.MIN_NORMAL, Double.MAX_VALUE, context),
                CargoDataJson.requiredDouble(json, "earned_amount_k", Double.MIN_NORMAL, Double.MAX_VALUE, context),
                CargoDataJson.requiredDouble(json, "carrier_time_k_seconds", Double.MIN_NORMAL, Double.MAX_VALUE, context),
                CargoDataJson.requiredDouble(json, "total_weight_k", Double.MIN_NORMAL, Double.MAX_VALUE, context),
                CargoDataJson.requiredDouble(json, "integrity_score_step", 0.001D, 1.0D, context));
        }

        public double carrierTimeKTicks() {
            return carrierTimeKSeconds * 20.0D;
        }
    }

    public record License(String initialLevel, List<LicenseLevel> levels) {
        public License {
            initialLevel = CargoLevel.normalize(initialLevel);
            levels = List.copyOf(levels);
        }

        private static License fromJson(JsonObject json, String parentContext) {
            String context = "license in " + parentContext;
            String initial = normalizeStandardLevel(
                CargoDataJson.requiredString(json, "initial_level", context), "initial_level", context);
            JsonArray array = requiredArray(json, "levels", context);
            List<LicenseLevel> levels = new ArrayList<>();
            Set<String> seen = new java.util.LinkedHashSet<>();
            int previousExperience = -1;
            for (JsonElement element : array) {
                if (element == null || !element.isJsonObject()) {
                    throw new IllegalArgumentException("license levels entries must be objects in " + context);
                }
                JsonObject row = element.getAsJsonObject();
                String level = normalizeStandardLevel(
                    CargoDataJson.requiredString(row, "level", context), "level", context);
                int experience = CargoDataJson.requiredInt(row, "required_experience", 0, Integer.MAX_VALUE, context);
                if (!seen.add(level)) throw new IllegalArgumentException("Duplicate license level " + level + " in " + context);
                if (experience <= previousExperience && !levels.isEmpty()) {
                    throw new IllegalArgumentException("required_experience must increase strictly in " + context);
                }
                levels.add(new LicenseLevel(level, experience));
                previousExperience = experience;
            }
            if (!seen.equals(Set.copyOf(STANDARD_LEVELS))) {
                throw new IllegalArgumentException("license levels must contain exactly " + STANDARD_LEVELS + " in " + context);
            }
            if (!levels.stream().map(LicenseLevel::level).toList().equals(STANDARD_LEVELS)) {
                throw new IllegalArgumentException("license levels must be ordered " + STANDARD_LEVELS + " in " + context);
            }
            if (levels.getFirst().requiredExperience() != 0) {
                throw new IllegalArgumentException("The first license level must require 0 experience in " + context);
            }
            if (!seen.contains(initial)) throw new IllegalArgumentException("Unknown initial_level " + initial + " in " + context);
            return new License(initial, levels);
        }
    }

    public record LicenseLevel(String level, int requiredExperience) {
        public LicenseLevel {
            level = CargoLevel.normalize(level);
            requiredExperience = Math.max(0, requiredExperience);
        }
    }

    public record CargoContainerPoints(Map<String, Integer> pointBudgetByLicense) {
        public CargoContainerPoints {
            pointBudgetByLicense = Map.copyOf(pointBudgetByLicense);
        }

        private static CargoContainerPoints fromJson(JsonObject json, String parentContext) {
            String context = "cargo_container_points in " + parentContext;
            JsonObject budgets = requiredObject(json, "point_budget_by_license", context);
            Map<String, Integer> values = new LinkedHashMap<>();
            for (String level : STANDARD_LEVELS) {
                values.put(level, CargoDataJson.requiredInt(budgets, level, 0, 1_000_000, context));
            }
            for (String key : budgets.keySet()) {
                if (!STANDARD_LEVELS.contains(key)) {
                    throw new IllegalArgumentException("Unknown license point budget " + key + " in " + context);
                }
            }
            int previous = -1;
            for (String level : STANDARD_LEVELS) {
                int value = values.get(level);
                if (value < previous) throw new IllegalArgumentException("point budgets must not decrease in " + context);
                previous = value;
            }
            return new CargoContainerPoints(values);
        }

        public int budget(String licenseLevel) {
            return CargoLevel.isValid(licenseLevel)
                ? pointBudgetByLicense.getOrDefault(CargoLevel.normalize(licenseLevel), 0) : 0;
        }
    }

    private static JsonObject requiredObject(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException("Missing object field " + field + " in " + context);
        }
        return value.getAsJsonObject();
    }

    private static JsonArray requiredArray(JsonObject json, String field, String context) {
        JsonElement value = json.get(field);
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().isEmpty()) {
            throw new IllegalArgumentException("Missing non-empty array field " + field + " in " + context);
        }
        return value.getAsJsonArray();
    }

    private static String normalizeStandardLevel(String raw, String field, String context) {
        if (!CargoLevel.isValid(raw)) {
            throw new IllegalArgumentException("Unknown " + field + " " + raw + " in " + context);
        }
        String normalized = CargoLevel.normalize(raw);
        if (!STANDARD_LEVELS.contains(normalized)) {
            throw new IllegalArgumentException("Unknown " + field + " " + raw + " in " + context);
        }
        return normalized;
    }
}
