package cn.or15.cargoverse.cargo.fluid;

import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.cargo.transport.*;
import com.google.gson.*;
import java.util.Set;

public final class FluidCargoLoadCodec {
    public static CompoundTag encode(FluidCargoLoad load) {
        var tag=new CompoundTag(); tag.putInt("Version",1);
        tag.putString("Fluid",load.identity().fluidId().toString()); tag.put("Components",load.identity().components());
        tag.putInt("Amount",load.amount()); tag.putString("Profile",load.transport().rules().profileId().toString());
        var rules=new JsonObject(); rules.addProperty("schema_version",3); rules.addProperty("cargo_class","liquid");
        rules.addProperty("unit_mass",load.transport().massPerBucket()); rules.addProperty("decal",load.transport().decal().toString());
        rules.addProperty("admission_policy","standard"); rules.add("transport_requirements",load.transport().rules().requirements());
        tag.putString("Transport",rules.toString()); if(load.clock()!=null) tag.put("Clock",load.clock().save());
        return tag;
    }
    public static FluidCargoLoad decode(CompoundTag tag, HolderLookup.Provider registries) {
        if(!Set.of("Version","Fluid","Components","Amount","Profile","Transport","Clock").containsAll(tag.getAllKeys())
            || !tag.contains("Version",Tag.TAG_INT) || tag.getInt("Version")!=1
            || !tag.contains("Fluid",Tag.TAG_STRING) || !tag.contains("Components",Tag.TAG_COMPOUND)
            || !tag.contains("Amount",Tag.TAG_INT) || !tag.contains("Profile",Tag.TAG_STRING)
            || !tag.contains("Transport",Tag.TAG_STRING) || tag.getString("Transport").length()>65536
            || tag.contains("Clock") && !tag.contains("Clock",Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Invalid fluid cargo envelope");
        var identity=new FluidCargoIdentity(ResourceLocation.parse(tag.getString("Fluid")),tag.getCompound("Components"));
        identity.restore(registries);
        return new FluidCargoLoad(identity,tag.getInt("Amount"),new FluidTransportSnapshot(ItemTransportProfile.fromSnapshot(
            ResourceLocation.parse(tag.getString("Profile")),JsonParser.parseString(tag.getString("Transport")).getAsJsonObject()).snapshot()),
            tag.contains("Clock")?CargoLossClock.load(tag.getCompound("Clock")):null);
    }
    private FluidCargoLoadCodec() {}
}
