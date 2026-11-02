package cn.or15.cargoverse.cargo.entity;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;

/** A value record owns a defensive copy of the complete native save, never a live entity. */
public record LivingCargoEntity(UUID uuid,CompoundTag data,float health,float maxHealth) {
    public LivingCargoEntity {
        java.util.Objects.requireNonNull(uuid); data=data.copy();
        if(!Float.isFinite(health)||!Float.isFinite(maxHealth)||health<=0||maxHealth<=0||health>maxHealth
            ||!data.hasUUID("UUID")||!uuid.equals(data.getUUID("UUID")) || data.sizeInBytes()>262144
            || data.contains("Passengers") || data.contains("Leash")) throw new IllegalArgumentException("Invalid living entity payload");
        data.putFloat("Health",health);
    }
    @Override public CompoundTag data() { return data.copy(); }
    public long dataSize() { return data.sizeInBytes(); }
    public long storedSize() { return write().sizeInBytes(); }
    public static LivingCargoEntity capture(Mob mob) {
        var tag=new CompoundTag(); if(!mob.save(tag)) throw new IllegalArgumentException("Entity cannot be saved");
        return new LivingCargoEntity(mob.getUUID(),tag,mob.getHealth(),mob.getMaxHealth());
    }
    public LivingCargoEntity damage(float damage) {
        return damage>=health?null:new LivingCargoEntity(uuid,data,health-damage,maxHealth);
    }
    public CompoundTag write() {
        var tag=new CompoundTag();tag.putUUID("Id",uuid);tag.put("Entity",data());tag.putFloat("Health",health);tag.putFloat("MaxHealth",maxHealth);
        return tag;
    }
    public static LivingCargoEntity read(CompoundTag tag) {
        if(!tag.hasUUID("Id")) throw new IllegalArgumentException("Entity UUID missing");
        return new LivingCargoEntity(tag.getUUID("Id"),tag.getCompound("Entity"),tag.getFloat("Health"),tag.getFloat("MaxHealth"));
    }
}
