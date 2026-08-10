package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.trade.CargoType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record CargoValueConstants(
    Map<String, CargoTypeConstant> cargoTypes,
    Map<String, CargoLevelConstant> cargoLevels
) {
    public static final CargoValueConstants EMPTY = new CargoValueConstants(Map.of(), Map.of());

    public CargoValueConstants {
        cargoTypes = cargoTypes == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(cargoTypes));
        cargoLevels = cargoLevels == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(cargoLevels));
    }

    public static CargoValueConstants fromJson(JsonObject json) {
        if (json == null || !json.has("cargo_type_constant") || !json.get("cargo_type_constant").isJsonObject()) {
            throw new IllegalArgumentException("Missing required cargo_type_constant object");
        }
        if (!json.has("cargo_level_constant") || !json.get("cargo_level_constant").isJsonObject()) {
            throw new IllegalArgumentException("Missing required cargo_level_constant object");
        }

        Map<String, CargoTypeConstant> types = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("cargo_type_constant").entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) continue;
            String type = CargoType.normalize(entry.getKey());
            if (types.containsKey(type)) {
                throw new IllegalArgumentException("Duplicate cargo type constant after normalization: " + entry.getKey());
            }
            JsonObject value = entry.getValue().getAsJsonObject();
            types.put(type, new CargoTypeConstant(
                requiredNonNegativeDouble(value, "base_mass", "cargo type " + type),
                requiredNonNegativeInt(value, "base_buy_price", "cargo type " + type),
                requiredNonNegativeInt(value, "base_sell_price", "cargo type " + type),
                requiredNonNegativeInt(value, "license_experience", "cargo type " + type),
                requiredNonNegativeInt(value, "trade_point_experience", "cargo type " + type)
            ));
        }

        Map<String, CargoLevelConstant> levels = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("cargo_level_constant").entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) continue;
            String level = CargoLevel.normalize(entry.getKey());
            if (levels.containsKey(level)) {
                throw new IllegalArgumentException("Duplicate cargo level constant after normalization: " + entry.getKey());
            }
            JsonObject value = entry.getValue().getAsJsonObject();
            levels.put(level, new CargoLevelConstant(
                optionalNonNegativeMultiplier(value, "price_multiplier"),
                optionalNonNegativeMultiplier(value, "license_multiplier"),
                optionalNonNegativeMultiplier(value, "prosperity_multiplier"),
                optionalNonNegativeMultiplier(value, "mass_multiplier"),
                requiredNonNegativeInt(value, "cargo_units", "cargo level " + level)
            ));
        }
        return new CargoValueConstants(types, levels);
    }

    public CargoTypeConstant cargoType(String cargoType) {
        return this.cargoTypes.getOrDefault(CargoType.normalize(cargoType), CargoTypeConstant.ZERO);
    }

    public CargoLevelConstant cargoLevel(String cargoLevel) {
        return this.cargoLevels.getOrDefault(CargoLevel.normalize(cargoLevel), CargoLevelConstant.IDENTITY);
    }

    private static int requiredNonNegativeInt(JsonObject json, String field, String owner) {
        if (!json.has(field) || !json.get(field).isJsonPrimitive()) {
            throw new IllegalArgumentException("Missing required " + field + " for " + owner);
        }
        int value = json.get(field).getAsInt();
        if (value < 0) throw new IllegalArgumentException(field + " must be non-negative for " + owner);
        return value;
    }

    private static double requiredNonNegativeDouble(JsonObject json, String field, String owner) {
        if (!json.has(field) || !json.get(field).isJsonPrimitive()) {
            throw new IllegalArgumentException("Missing required " + field + " for " + owner);
        }
        double value = json.get(field).getAsDouble();
        if (!Double.isFinite(value) || value < 0.0D || value > 1_000_000.0D) {
            throw new IllegalArgumentException(field + " must be finite and in [0, 1000000] for " + owner);
        }
        return value;
    }

    private static double optionalNonNegativeMultiplier(JsonObject json, String field) {
        if (!json.has(field) || !json.get(field).isJsonPrimitive()) return 1.0D;
        double value = json.get(field).getAsDouble();
        if (!Double.isFinite(value) || value < 0.0D || value > 1_000.0D) {
            throw new IllegalArgumentException(field + " must be finite and in [0, 1000]");
        }
        return value;
    }

    public record CargoTypeConstant(double baseMass, int baseBuyPrice, int baseSellPrice,
                                    int licenseExperience, int tradePointExperience) {
        public static final CargoTypeConstant ZERO = new CargoTypeConstant(0.0D, 0, 0, 0, 0);
    }

    public record CargoLevelConstant(double priceMultiplier, double licenseMultiplier,
                                     double prosperityMultiplier, double massMultiplier,
                                     int cargoUnits) {
        public static final CargoLevelConstant IDENTITY = new CargoLevelConstant(1.0D, 1.0D, 1.0D, 1.0D, 0);
    }
}
