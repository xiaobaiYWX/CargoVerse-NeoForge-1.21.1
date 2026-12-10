package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/** License terms declared by a natural station. */
public record RegistrationPointDefinition(String licenseType, String initialLicenseLevel,
                                          int minProsperityLevel) {
    public static RegistrationPointDefinition fromJson(ResourceLocation stationId, JsonObject json) {
        String context = "registration at " + stationId;
        for (String key : json.keySet()) {
            if (!Set.of("license_type", "initial_license_level", "min_prosperity_level").contains(key)) {
                throw new IllegalArgumentException("Unknown field " + key + " in " + context);
            }
        }
        String licenseType = CargoDataJson.requiredString(json, "license_type", context);
        if (licenseType.length() > 64) {
            throw new IllegalArgumentException("Registration license type exceeds 64 characters in " + context);
        }
        String level = json.has("initial_license_level")
            ? CargoDataJson.requiredString(json, "initial_license_level", context) : "S";
        if (!Set.of("S", "M", "L", "X", "XL").contains(level)) {
            throw new IllegalArgumentException("Unknown initial license level in " + context);
        }
        int minimum = json.has("min_prosperity_level")
            ? CargoDataJson.requiredInt(json, "min_prosperity_level", 0, 100, context) : 0;
        return new RegistrationPointDefinition(licenseType, level, minimum);
    }
}
