package cn.or15.cargoverse.playertrade.enclosure;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.*;

/** Fresh world occupancy plus this batch's reservations. Manual excess is never removed. */
public final class EnclosureAdmission {
    private final Map<EnclosureRegion,Integer> remaining=new LinkedHashMap<>();
    public EnclosureAdmission(ServerLevel level,List<EnclosureRegion> regions) {
        for(var region:regions) remaining.computeIfAbsent(region,area->freeSlots(level,area));
    }
    private static int freeSlots(ServerLevel level,EnclosureRegion area) {
        if(area.capacity()==0)return 0;
        var occupants=new ArrayList<Mob>();
        // Once full, additional manually placed mobs cannot change the admission decision.
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class),area.bounds(),
            mob->mob.isAlive()&&!mob.isRemoved()&&area.contains(mob.position()),occupants,area.capacity());
        return area.capacity()-occupants.size();
    }
    public boolean hasSpace() { return remaining.values().stream().anyMatch(value->value>0); }
    public boolean reserve(Vec3 position,AABB bounds) {
        if(remaining.keySet().stream().noneMatch(area->area.contains(bounds)))return false;
        // A position in overlapping linked enclosures must respect every affected limit.
        for(var entry:remaining.entrySet())if(entry.getKey().contains(position)&&entry.getValue()==0)return false;
        remaining.replaceAll((area,value)->area.contains(position)?value-1:value);
        return true;
    }
}
