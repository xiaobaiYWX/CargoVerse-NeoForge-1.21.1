package cn.or15.cargoverse.cargo.fluid;

import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.cargo.transport.*;
import com.google.gson.*;
import java.util.Set;

public final class FluidCargoLoadCodec {
    public static CompoundTag encode(FluidCargoLoad load) {
        var tag=new CompoundTag(); tag.putInt("Version",2);
        tag.putString("Fluid",load.identity().fluidId().toString()); tag.put("Components",load.identity().components());
        tag.putInt("Amount",load.amount()); tag.putString("Profile",load.transport().rules().profileId().toString());
        var rules=new JsonObject(); rules.addProperty("schema_version",3); rules.addProperty("cargo_class","liquid");
        rules.addProperty("unit_mass",load.transport().massPerBucket()); rules.addProperty("decal",load.transport().decal().toString());
        rules.addProperty("admission_policy","standard"); rules.add("transport_requirements",load.transport().rules().requirements());
        rules.add("transport",cn.or15.cargoverse.cargo.transport.model.TransportJson.writeProperties(load.transport().properties()));
        tag.putString("Transport",rules.toString()); cn.or15.cargoverse.cargo.transport.TransportSessionCodec.write(tag,load.session());
        return tag;
    }
    public static FluidCargoLoad decode(CompoundTag tag, HolderLookup.Provider registries) {
        if(!Set.of("Version","Fluid","Components","Amount","Profile","Transport","TransportSession").equals(tag.getAllKeys())
            || !tag.contains("Version",Tag.TAG_INT) || tag.getInt("Version")!=2
            || !tag.contains("Fluid",Tag.TAG_STRING) || !tag.contains("Components",Tag.TAG_COMPOUND)
            || !tag.contains("Amount",Tag.TAG_INT) || !tag.contains("Profile",Tag.TAG_STRING)
            || !tag.contains("Transport",Tag.TAG_STRING) || tag.getString("Transport").length()>65536
            ) throw new IllegalArgumentException("Invalid fluid cargo envelope");
        var identity=new FluidCargoIdentity(ResourceLocation.parse(tag.getString("Fluid")),tag.getCompound("Components"));
        identity.restore(registries);
        return new FluidCargoLoad(identity,tag.getInt("Amount"),new FluidTransportSnapshot(ItemTransportProfile.fromSnapshot(
            ResourceLocation.parse(tag.getString("Profile")),JsonParser.parseString(tag.getString("Transport")).getAsJsonObject()).snapshot()),
            TransportSessionCodec.read(tag));
    }
    private FluidCargoLoadCodec() {}
}
