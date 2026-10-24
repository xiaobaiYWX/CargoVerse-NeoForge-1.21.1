package cn.or15.cargoverse.cargo.fluid;

import cn.or15.cargoverse.cargo.data.*;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Set;

/** data/<fluid namespace>/cargoverse_fluid_properties/liquid/<fluid path>.json. */
public record FluidPropertyDefinition(ResourceLocation fluid, FluidTransportSnapshot snapshot) {
    public static final String DIRECTORY = "cargoverse_fluid_properties";
    public static FluidPropertyDefinition fromJson(ResourceLocation file, JsonObject json) {
        String context = "fluid properties " + file;
        if (!Set.of("schema_version", "form", "mass_per_bucket", "decal", "transport_requirements", "transport").containsAll(json.keySet()))
            throw new IllegalArgumentException("Unknown fields in " + context);
        int version=CargoDataJson.requiredInt(json,"schema_version",1,2,context);
        if (!"liquid".equals(CargoDataJson.requiredString(json,"form",context)) || !file.getPath().startsWith("liquid/"))
            throw new IllegalArgumentException("Fluid form/path mismatch");
        if (version==1 && !json.has("transport_requirements")) throw new IllegalArgumentException("Missing transport_requirements");
        if (version==2 && json.has("transport_requirements")) throw new IllegalArgumentException("Use transport instead of transport_requirements");
        if (version==1 && json.has("transport")) throw new IllegalArgumentException("Numeric transport requires schema_version 2");
        var id = ResourceLocation.fromNamespaceAndPath(file.getNamespace(),file.getPath().substring(7));
        if (id.toString().equals("minecraft:empty")) throw new IllegalArgumentException("Empty fluid is not cargo");
        return new FluidPropertyDefinition(id, new FluidTransportSnapshot(new ItemTransportProfile(file,CargoClass.LIQUID,
            CargoDataJson.requiredDouble(json,"mass_per_bucket",0,1_000_000,context),
            CargoDataJson.affixSpecs(json,"transport_requirements",context),3,ItemAdmissionPolicy.STANDARD,
            CargoDataJson.requiredResourceLocation(json,"decal",context),
            json.has("transport") ? cn.or15.cargoverse.cargo.transport.model.TransportJson.properties(json.getAsJsonObject("transport"),context+".transport")
                : cn.or15.cargoverse.cargo.transport.model.TransportProperties.NONE).snapshot()));
    }
    public static FluidTransportSnapshot fallback() {
        return new FluidTransportSnapshot(new ItemTransportProfile(ResourceLocation.parse("cargoverse:default_liquid"),
            CargoClass.LIQUID,1,List.of(),3,ItemAdmissionPolicy.STANDARD,ItemPropertyDefinition.DEFAULT_DECAL).snapshot());
    }
}
