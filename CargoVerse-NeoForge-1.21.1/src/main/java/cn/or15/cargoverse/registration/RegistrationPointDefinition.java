package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Registration contract; the signing manufacturer supplies its starter blueprint. */
public record RegistrationPointDefinition(ResourceLocation id, String displayName,
    String licenseType, String initialLicenseLevel) {
    public static final String DIRECTORY =
        "trade_points/trade_points_subfunctions/registration_point_definitions";
    public static final String MODULE = "registration_point";

    public static RegistrationPointDefinition fromJson(ResourceLocation id, JsonObject json) {
        String context = "registration point " + id;
        CargoDataJson.requireSchemaVersion(json, context);
        String name = CargoDataJson.requiredString(json, "display_name", context);
        if (name.length() > 64) throw new IllegalArgumentException("Registration name exceeds 64 characters: " + id);
        String licenseType = CargoDataJson.requiredString(json, "license_type", context);
        if (licenseType.length() > 64)
            throw new IllegalArgumentException("Registration license type exceeds 64 characters: " + id);
        String level = CargoDataJson.requiredString(json, "initial_license_level", context);
        if (!Set.of("S", "M", "L", "X", "XL").contains(level))
            throw new IllegalArgumentException("Unknown initial license level in " + id);
        if (json.has("registration_rewards") || json.has("reputation_rewards")) {
            throw new IllegalArgumentException("Registration rewards are removed in " + context
                + "; configure starter_container on the manufacturer definition");
        }
        return new RegistrationPointDefinition(id, name, licenseType, level);
    }
}
