package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Frozen transport-rule codec and builder. Live datapacks use one ItemPropertyDefinition per item. */
public record ItemTransportProfile(ResourceLocation id, CargoClass cargoClass, double unitMass,
                                   List<CargoAffixSpec> requirements,
                                   int schemaVersion, ItemAdmissionPolicy admissionPolicy, ResourceLocation decal,
                                   cn.or15.cargoverse.cargo.transport.model.TransportProperties properties) {
    public ItemTransportProfile(ResourceLocation id, CargoClass cargoClass, double unitMass, List<CargoAffixSpec> requirements,
        int schemaVersion, ItemAdmissionPolicy admissionPolicy, ResourceLocation decal) {
        this(id,cargoClass,unitMass,requirements,schemaVersion,admissionPolicy,decal,
            cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE);
    }
    public ItemTransportProfile(ResourceLocation id, CargoClass cargoClass, double unitMass,
        ResourceLocation membershipTag, List<CargoAffixSpec> requirements, int schemaVersion,
        ItemAdmissionPolicy admissionPolicy) {
        this(id,cargoClass,unitMass,requirements,schemaVersion,admissionPolicy,
            ResourceLocation.parse("cargoverse:decal_" + cargoClass.decalId()));
    }
    public ItemTransportProfile(ResourceLocation id, CargoClass cargoClass, double unitMass,
        ResourceLocation membershipTag, List<CargoAffixSpec> requirements) {
        this(id,cargoClass,unitMass,membershipTag,requirements,cargoClass.current()?2:1,ItemAdmissionPolicy.STANDARD);
    }
    private static final Set<String> FIELDS = Set.of("schema_version", "cargo_class", "unit_mass",
        "transport_requirements", "admission_policy", "decal", "transport");

    public ItemTransportProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(cargoClass, "cargoClass");
        Objects.requireNonNull(admissionPolicy, "admissionPolicy");
        Objects.requireNonNull(decal, "decal");
        Objects.requireNonNull(properties, "properties");
        if (schemaVersion < 1 || schemaVersion > 3 || schemaVersion == 3 && !cargoClass.current())
            throw new IllegalArgumentException("Invalid transport schema/class");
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

    /** Old schemas are read only for frozen loads, never a live datapack fallback. */
    public static ItemTransportProfile fromSnapshot(ResourceLocation id, JsonObject json) {
        return parse(id,json);
    }

    private static ItemTransportProfile parse(ResourceLocation id, JsonObject json) {
        String context = "item transport profile " + id;
        for (String field : json.keySet()) {
            if (!FIELDS.contains(field)) throw new IllegalArgumentException("Unknown field " + field + " in " + context);
        }
        int schema = CargoDataJson.requiredInt(json,"schema_version",1,3,context);
        if (!json.has("transport_requirements"))
            throw new IllegalArgumentException("Missing transport_requirements in " + context);
        if (schema == 1 && json.has("admission_policy")) throw new IllegalArgumentException("Legacy policy field");
        String classId = CargoDataJson.requiredString(json, "cargo_class", context);
        CargoClass cargoClass = CargoClass.require(classId);
        return new ItemTransportProfile(id, cargoClass,
            CargoDataJson.requiredDouble(json, "unit_mass", 0, 1_000_000, context),
            CargoDataJson.affixSpecs(json, "transport_requirements", context), schema,
            schema == 1 ? ItemAdmissionPolicy.STANDARD : ItemAdmissionPolicy.require(
                CargoDataJson.requiredString(json,"admission_policy",context)),
            schema == 3 ? CargoDataJson.requiredResourceLocation(json,"decal",context)
                : ResourceLocation.parse("cargoverse:decal_" + cargoClass.decalId()),
            json.has("transport") ? cn.or15.cargoverse.cargo.transport.model.TransportJson.properties(json.getAsJsonObject("transport"),context+".transport")
                : cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE);
    }

    public ItemTransportSnapshot snapshot() {
        return new ItemTransportSnapshot(id, cargoClass, unitMass, requirements, schemaVersion, admissionPolicy,
            id.toString().equals("cargoverse:default"), decal, properties);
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
