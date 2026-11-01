package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** Read-only world stock. Cached for one second; topology and property reloads invalidate immediately. */
public final class PlayerTradeLivingInventory {
    private long sampledAt=Long.MIN_VALUE, revision=-1;
    private List<Area> sampledAreas=List.of();
    private List<PlayerWarehouseRow> rows=List.of();
    private record Area(BlockPos packer, UUID id, AABB bounds) {}
    private static List<Area> areas(PlayerTradePointBlockEntity core) {
        if(!(core.getLevel() instanceof ServerLevel level) || !core.isAvailable()) return List.of();
        var result=new ArrayList<Area>();
        for(var pos:core.componentPositions(PlayerTradePointComponentType.BIO_PACKER)) {
            if(!core.isBoundComponent(PlayerTradePointComponentType.BIO_PACKER,pos)
                || !PlayerTradeLogisticsEndpoints.loaded(level,pos)
                || !(level.getBlockEntity(pos) instanceof PlayerBioPackerBlockEntity packer)
                || !Objects.equals(core.tradePointId(),packer.tradePointId()) || !packer.isAreaUsable()) continue;
            var bounds=packer.areaBounds();
            boolean loaded=true;
            for(int x=((int)Math.floor(bounds.minX))>>4;x<=((int)Math.floor(bounds.maxX))>>4;x++)
                for(int z=((int)Math.floor(bounds.minZ))>>4;z<=((int)Math.floor(bounds.maxZ))>>4;z++)
                    loaded &= level.getChunkSource().hasChunk(x,z);
            if(loaded) result.add(new Area(pos,packer.areaId(),bounds));
        }
        return List.copyOf(result);
    }
    public boolean available(PlayerTradePointBlockEntity core) { return !areas(core).isEmpty(); }
    public List<PlayerWarehouseRow> snapshot(PlayerTradePointBlockEntity core) {
        var areas=areas(core);
        if(!(core.getLevel() instanceof ServerLevel level) || areas.isEmpty()) { sampledAreas=List.of(); rows=List.of(); return rows; }
        long now=level.getGameTime(), nextRevision=CargoDataReloadListener.INSTANCE.revision();
        if(areas.equals(sampledAreas) && revision==nextRevision && now>=sampledAt && now-sampledAt<20) return rows;
        var data=CargoDataReloadListener.INSTANCE.get();
        var counts=new TreeMap<ResourceLocation,Integer>();
        var seen=new HashSet<UUID>();
        for(var area:areas) for(var mob:level.getEntitiesOfClass(Mob.class,area.bounds(),mob -> eligible(mob,data))) {
            if(!area.bounds().contains(mob.position()) || !seen.add(mob.getUUID())) continue;
            counts.merge(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()),1,Integer::sum);
        }
        rows=counts.entrySet().stream().limit(512).map(entry -> new PlayerWarehouseRow(CargoSelectors.living(entry.getKey()).toString(),
            entry.getValue(),entry.getValue(),0,0,false,false,BuiltInRegistries.ENTITY_TYPE.get(entry.getKey()).getDescription().getString(),1)).toList();
        sampledAreas=areas; sampledAt=now; revision=nextRevision; return rows;
    }
    private static boolean eligible(Mob mob, cn.or15.cargoverse.cargo.data.CargoDataSet data) {
        // Recognition is an opt-in projection; never serialize, remove, tick or mutate the entity here.
        return mob.isAlive() && !mob.isRemoved() && !mob.isPassenger() && !mob.isVehicle()
            && !mob.isMultipartEntity() && mob.canChangeDimensions(levelOf(mob),levelOf(mob))
            && !mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
            && !mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.CAPTURING_NOT_SUPPORTED)
            && data.entityProperties(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())).isPresent();
    }
    private static ServerLevel levelOf(Mob mob) { return (ServerLevel)mob.level(); }
}
