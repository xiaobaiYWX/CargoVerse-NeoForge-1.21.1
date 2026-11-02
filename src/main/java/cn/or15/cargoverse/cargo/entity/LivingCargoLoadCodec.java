package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.transport.*;
import com.google.gson.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;

public final class LivingCargoLoadCodec {
    public static CompoundTag encode(LivingCargoLoad load) {
        var tag=new CompoundTag();tag.putInt("Version",1);tag.putString("Species",load.identity().entityType().toString());
        tag.putInt("Space",load.spacePerEntity());tag.put("Chamber",load.chamber().write());
        var individuals=new ListTag();load.entities().forEach(e->individuals.add(e.write()));tag.put("Individuals",individuals);
        tag.putString("Profile",load.transport().profileId().toString());var rules=new JsonObject();
        rules.addProperty("schema_version",3);rules.addProperty("cargo_class","living");rules.addProperty("unit_mass",load.transport().unitMass());
        rules.addProperty("decal",load.transport().decal().toString());rules.addProperty("admission_policy","standard");
        rules.add("transport_requirements",load.transport().requirements());rules.add("transport",cn.or15.cargoverse.cargo.transport.model.TransportJson.writeProperties(load.transport().properties()));
        tag.putString("Transport",rules.toString());TransportSessionCodec.write(tag,load.session());return tag;
    }
    public static LivingCargoLoad decode(CompoundTag tag,HolderLookup.Provider registries) {
        if(!Set.of("Version","Species","Space","Chamber","Individuals","Profile","Transport","TransportSession").equals(tag.getAllKeys())
            ||!tag.contains("Version",Tag.TAG_INT)||!tag.contains("Space",Tag.TAG_INT)||!tag.contains("Chamber",Tag.TAG_COMPOUND)||!tag.contains("Individuals",Tag.TAG_LIST)
            ||!tag.contains("Species",Tag.TAG_STRING)||!tag.contains("Profile",Tag.TAG_STRING)||!tag.contains("Transport",Tag.TAG_STRING)
            ||tag.getInt("Version")!=1||tag.sizeInBytes()>5000000||tag.getString("Transport").length()>65536) throw new IllegalArgumentException("Invalid living cargo envelope");
        var id=ResourceLocation.parse(tag.getString("Species"));if(!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) throw new IllegalArgumentException("Unknown living entity type "+id);
        var rows=tag.getList("Individuals",Tag.TAG_COMPOUND);if(rows.isEmpty()) throw new IllegalArgumentException("Invalid living count");
        var individuals=new ArrayList<LivingCargoEntity>();for(int i=0;i<rows.size();i++) individuals.add(LivingCargoEntity.read(rows.getCompound(i)));
        var rules=ItemTransportProfile.fromSnapshot(ResourceLocation.parse(tag.getString("Profile")),JsonParser.parseString(tag.getString("Transport")).getAsJsonObject()).snapshot();
        return new LivingCargoLoad(new LivingCargoIdentity(id),individuals,tag.getInt("Space"),rules,LivingChamber.read(tag.getCompound("Chamber")),TransportSessionCodec.read(tag));
    }
    private LivingCargoLoadCodec() {}
}
