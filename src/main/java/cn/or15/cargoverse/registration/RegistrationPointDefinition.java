package cn.or15.cargoverse.registration;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Registration contract and its one-time starter rewards. */
public record RegistrationPointDefinition(ResourceLocation id, String displayName,
    String licenseType, String initialLicenseLevel, ResourceLocation starterContainer,
    List<ItemReward> items, int reputationReward) {
    public static final String DIRECTORY =
        "trade_points/trade_points_subfunctions/registration_point_definitions";
    public static final String MODULE = "registration_point";
    public RegistrationPointDefinition {
        items = List.copyOf(items);
    }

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
        JsonObject rewards = json.getAsJsonObject("registration_rewards");
        ResourceLocation starter = rewards.has("starter_container")
            ? CargoDataJson.requiredResourceLocation(rewards.getAsJsonObject("starter_container"), "definition", context)
            : null;
        List<ItemReward> items = new ArrayList<>();
        if (rewards.has("items")) for (var element : rewards.getAsJsonArray("items")) {
            var item = element.getAsJsonObject();
            items.add(new ItemReward(CargoDataJson.requiredResourceLocation(item, "item", context),
                CargoDataJson.requiredInt(item, "count", 1, 4096, context)));
        }
        if (items.size() > 64) throw new IllegalArgumentException("Too many registration item rewards: " + id);
        if (!json.has("reputation_rewards")
            || !json.get("reputation_rewards").isJsonObject()) {
            throw new IllegalArgumentException(
                "reputation_rewards must be an object in " + context);
        }
        JsonObject reputation = json.getAsJsonObject("reputation_rewards");
        int reputationReward = CargoDataJson.requiredInt(reputation,
            "reputation_rewards", 0, 1_000_000,
            context + ".reputation_rewards");
        return new RegistrationPointDefinition(id, name, licenseType, level,
            starter, items, reputationReward);
    }

    public record ItemReward(ResourceLocation item, int count) {}
}
