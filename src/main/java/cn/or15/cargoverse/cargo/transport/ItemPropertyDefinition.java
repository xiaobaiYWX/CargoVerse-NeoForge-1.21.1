package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.data.CargoDataJson;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** One file owns one registered item. The namespace and form/path identify its item, not a membership tag. */
public record ItemPropertyDefinition(ResourceLocation id, ResourceLocation item, CargoClass form,
    double unitMass, ResourceLocation decal, ItemAdmissionPolicy admission,
    List<CargoAffixSpec> requirements, cn.or15.cargoverse.cargo.transport.model.TransportProperties properties) {
    public ItemPropertyDefinition(ResourceLocation id, ResourceLocation item, CargoClass form, double unitMass,
        ResourceLocation decal, ItemAdmissionPolicy admission, List<CargoAffixSpec> requirements) {
        this(id,item,form,unitMass,decal,admission,requirements,cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE);
    }
    public static final String DIRECTORY = "cargoverse_item_properties";
    public static final ResourceLocation DEFAULT_DECAL = cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.NONE_DECAL;
    private static final Set<String> FIELDS = Set.of("schema_version", "form", "unit_mass", "decal",
        "admission_policy", "transport_requirements", "transport");

    public ItemPropertyDefinition {
        java.util.Objects.requireNonNull(id);
        java.util.Objects.requireNonNull(item);
        java.util.Objects.requireNonNull(form);
        java.util.Objects.requireNonNull(decal);
        java.util.Objects.requireNonNull(admission);
        if (!form.current()) throw new IllegalArgumentException("Unsupported item form " + form);
        requirements = List.copyOf(requirements);
        // Reuse the same validation as frozen rules, including integer loss quantities and unique risks.
        new ItemTransportProfile(id, form, unitMass, requirements, 3, admission, decal);
    }

    public static ItemPropertyDefinition fromJson(ResourceLocation fileId, JsonObject json) {
        String context = "item properties " + fileId;
        for (String field : json.keySet()) if (!FIELDS.contains(field))
            throw new IllegalArgumentException("Unknown field " + field + " in " + context);
        int version=CargoDataJson.requiredInt(json, "schema_version", 1, 2, context);
        CargoClass form = CargoClass.require(CargoDataJson.requiredString(json, "form", context));
        if (!form.current()) throw new IllegalArgumentException("Removed form in " + context);
        String prefix = form.id() + "/";
        if (!fileId.getPath().startsWith(prefix) || fileId.getPath().length() <= prefix.length())
            throw new IllegalArgumentException("Form directory mismatch in " + context);
        if (version==1 && !json.has("transport_requirements"))
            throw new IllegalArgumentException("Missing transport_requirements in " + context);
        if (version==2 && json.has("transport_requirements")) throw new IllegalArgumentException("Use transport, not transport_requirements in "+context);
        if (version==1 && json.has("transport")) throw new IllegalArgumentException("Numeric transport requires schema_version 2 in "+context);
        ResourceLocation item = ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(),
            fileId.getPath().substring(prefix.length()));
        if (item.toString().equals("minecraft:air")) throw new IllegalArgumentException("Air is not cargo");
        return new ItemPropertyDefinition(fileId, item, form,
            CargoDataJson.requiredDouble(json, "unit_mass", 0, 1_000_000, context),
            CargoDataJson.requiredResourceLocation(json, "decal", context),
            ItemAdmissionPolicy.require(CargoDataJson.requiredString(json, "admission_policy", context)),
            CargoDataJson.affixSpecs(json, "transport_requirements", context),
            json.has("transport") ? cn.or15.cargoverse.cargo.transport.model.TransportJson.properties(json.getAsJsonObject("transport"),context+".transport")
                : cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE);
    }

    public ItemTransportSnapshot snapshot() {
        return new ItemTransportProfile(id, form, unitMass, requirements, 3, admission, decal, properties).snapshot();
    }

    /** Intentionally code-owned: absence of an addon definition does not require a fallback datapack file. */
    public static ItemTransportSnapshot fallback() {
        return new ItemTransportProfile(ResourceLocation.parse("cargoverse:default"), CargoClass.SOLID,
            0.1, List.of(), 3, ItemAdmissionPolicy.STANDARD, DEFAULT_DECAL).snapshot();
    }
}
