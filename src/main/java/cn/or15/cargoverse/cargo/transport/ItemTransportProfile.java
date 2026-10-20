package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Shared transport facts only: one item always consumes one capacity unit. */
public record ItemTransportProfile(ResourceLocation id, CargoClass cargoClass, double unitMass,
                                   ResourceLocation membershipTag, List<CargoAffixSpec> requirements) {
    public static final String DIRECTORY = "item_transport_profiles";
    private static final Set<String> FIELDS = Set.of("schema_version", "cargo_class", "unit_mass",
        "membership_tag", "transport_requirements");

    public ItemTransportProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(cargoClass, "cargoClass");
        if (!Double.isFinite(unitMass) || unitMass < 0 || unitMass > 1_000_000) {
            throw new IllegalArgumentException("Invalid transport unit mass in " + id);
        }
        requirements = List.copyOf(requirements);
        if (requirements.size() > CargoAffixSpec.MAX_AFFIXES) throw new IllegalArgumentException("Too many requirements");
        var ids = new java.util.HashSet<ResourceLocation>();
        for (CargoAffixSpec requirement : requirements) {
            if (!ids.add(requirement.id())) throw new IllegalArgumentException("Duplicate requirement " + requirement.id());
            validateLossParameters(requirement);
        }
    }

    /** Only the single default profile has no membership tag. */
    public boolean isDefault() { return membershipTag == null; }

    public static ItemTransportProfile fromJson(ResourceLocation id, JsonObject json) {
        String context = "item transport profile " + id;
        for (String field : json.keySet()) {
            if (!FIELDS.contains(field)) throw new IllegalArgumentException("Unknown field " + field + " in " + context);
        }
        CargoDataJson.requireSchemaVersion(json, context);
        String classId = CargoDataJson.requiredString(json, "cargo_class", context);
        CargoClass cargoClass = CargoClass.require(classId);
        return new ItemTransportProfile(id, cargoClass,
            CargoDataJson.requiredDouble(json, "unit_mass", 0, 1_000_000, context),
            json.has("membership_tag") ? CargoDataJson.requiredResourceLocation(json, "membership_tag", context) : null,
            CargoDataJson.affixSpecs(json, "transport_requirements", context));
    }

    public ItemTransportSnapshot snapshot() {
        return new ItemTransportSnapshot(id, cargoClass, unitMass, requirements);
    }

    private static void validateLossParameters(CargoAffixSpec spec) {
        JsonObject params = spec.parameters();
        String context = "item transport requirement " + spec.id();
        for (String removed : new String[]{"damage_amount", "damage_per_second", "time_limit_ticks", "base_integrity"}) {
            if (params.has(removed)) throw new IllegalArgumentException("Removed integrity parameter " + removed + " in " + context);
        }
        if ("radioactive".equals(spec.id().getPath())) return;
        CargoDataJson.requiredInt(params, "loss_count", 1, Integer.MAX_VALUE, context);
        if (!"fragile".equals(spec.id().getPath())) {
            CargoDataJson.requiredInt(params, "loss_interval_ticks", 1, Integer.MAX_VALUE, context);
        }
        if ("time_limit".equals(spec.id().getPath())) {
            CargoDataJson.requiredInt(params, "protection_ticks", 0, Integer.MAX_VALUE, context);
        }
    }
}
