package cn.or15.cargoverse.cargo.entity;

import cn.or15.cargoverse.cargo.data.CargoDataJson;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import java.util.Set;

/** Frozen habitat and bounded payload policy; carrying capacity is measured only in slots. */
public record LivingChamber(int maxEntityBytes,int maxTotalBytes,String environment) {
    public LivingChamber {
        if(maxEntityBytes<1024 || maxEntityBytes>262144 || maxTotalBytes<maxEntityBytes || maxTotalBytes>4194304
            || !Set.of("land","water").contains(environment)) throw new IllegalArgumentException("Invalid living chamber");
    }
    public static LivingChamber fromJson(JsonObject json,String context) {
        if(!Set.of("max_entity_bytes","max_total_bytes","environment").containsAll(json.keySet()))
            throw new IllegalArgumentException("Unknown living chamber field: "+context);
        return new LivingChamber(json.has("max_entity_bytes")?CargoDataJson.requiredInt(json,"max_entity_bytes",1024,262144,context):65536,
            json.has("max_total_bytes")?CargoDataJson.requiredInt(json,"max_total_bytes",1024,4194304,context):1048576,
            CargoDataJson.requiredString(json,"environment",context));
    }
    public boolean accepts(LivingCargoEntity entity,String habitat) {
        return environment.equals(habitat) && entity.dataSize()<=maxEntityBytes;
    }
    public CompoundTag write() {
        var tag=new CompoundTag();
        tag.putInt("EntityBytes",maxEntityBytes);tag.putInt("TotalBytes",maxTotalBytes);tag.putString("Environment",environment);return tag;
    }
    public static LivingChamber read(CompoundTag tag) { return new LivingChamber(tag.getInt("EntityBytes"),tag.getInt("TotalBytes"),tag.getString("Environment")); }
}
