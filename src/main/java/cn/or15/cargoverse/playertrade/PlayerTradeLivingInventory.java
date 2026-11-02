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
    private final Map<ResourceLocation,cn.or15.cargoverse.playertrade.item.ItemTradeOffer> offers=new LinkedHashMap<>();
    private net.minecraft.nbt.CompoundTag invalidOffers;
    public void invalidate() { sampledAt=Long.MIN_VALUE; }
    public void configure(ResourceLocation species,cn.or15.cargoverse.playertrade.item.ItemTradeOffer offer) {
        if(invalidOffers!=null) throw new IllegalStateException("Invalid living quotations");
        if(offer.equals(cn.or15.cargoverse.playertrade.item.ItemTradeOffer.DISABLED)) offers.remove(species);
        else { if(!offers.containsKey(species)&&offers.size()>=512) throw new IllegalStateException("Too many living quotations");offers.put(species,offer); }
        invalidate();
    }
    public net.minecraft.nbt.CompoundTag writeOffers() {
        if(invalidOffers!=null) return invalidOffers.copy();
        var tag=new net.minecraft.nbt.CompoundTag();var list=new net.minecraft.nbt.ListTag();
        offers.forEach((id,offer)-> {var row=new net.minecraft.nbt.CompoundTag();row.putString("Species",id.toString());
            row.putInt("Buy",offer.purchasePrice());row.putInt("Sell",offer.salePrice());row.putBoolean("Buying",offer.purchasesEnabled());row.putBoolean("Selling",offer.salesEnabled());list.add(row);});
        tag.put("Offers",list);return tag;
    }
    public void readOffers(net.minecraft.nbt.CompoundTag tag) {
        offers.clear();invalidOffers=null;invalidate();
        try {var rows=tag.getList("Offers",net.minecraft.nbt.Tag.TAG_COMPOUND);if(rows.size()>512) throw new IllegalArgumentException("Too many living offers");
            for(int i=0;i<rows.size();i++) {var row=rows.getCompound(i);configure(ResourceLocation.parse(row.getString("Species")),
                new cn.or15.cargoverse.playertrade.item.ItemTradeOffer(row.getInt("Buy"),row.getInt("Sell"),row.getBoolean("Buying"),row.getBoolean("Selling")));}
        } catch(RuntimeException failure) { offers.clear();invalidOffers=tag.copy(); }
    }
    public List<AABB> bounds(PlayerTradePointBlockEntity core) { return areas(core).stream().map(Area::bounds).toList(); }
    /** Fresh candidates for commits; observation caches never authorize a capture. */
    public List<Mob> candidates(PlayerTradePointBlockEntity core,ResourceLocation species) {
        if(!(core.getLevel() instanceof ServerLevel level)) return List.of();
        var data=CargoDataReloadListener.INSTANCE.get();var seen=new LinkedHashMap<UUID,Mob>();
        for(var area:areas(core)) for(var mob:level.getEntitiesOfClass(Mob.class,area.bounds(),mob->eligible(mob,data)
            && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).equals(species)))
            if(area.bounds().contains(mob.position())) seen.putIfAbsent(mob.getUUID(),mob);
        return seen.values().stream().sorted(Comparator.comparing(mob->mob.getUUID().toString())).toList();
    }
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
        if(sampledAt!=Long.MIN_VALUE && areas.equals(sampledAreas) && revision==nextRevision && now>=sampledAt && now-sampledAt<20) return rows;
        var data=CargoDataReloadListener.INSTANCE.get();
        var counts=new TreeMap<ResourceLocation,Integer>();
        var seen=new HashSet<UUID>();
        for(var area:areas) for(var mob:level.getEntitiesOfClass(Mob.class,area.bounds(),mob -> eligible(mob,data))) {
            if(!area.bounds().contains(mob.position()) || !seen.add(mob.getUUID())) continue;
            counts.merge(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()),1,Integer::sum);
        }
        var species=new TreeSet<>(counts.keySet());species.addAll(offers.keySet());
        rows=species.stream().limit(512).map(id -> {
            var offer=offers.getOrDefault(id,cn.or15.cargoverse.playertrade.item.ItemTradeOffer.DISABLED);
            return new PlayerWarehouseRow(CargoSelectors.living(id).toString(),counts.getOrDefault(id,0),Integer.MAX_VALUE,
                offer.purchasePrice(),offer.salePrice(),offer.purchasesEnabled(),offer.salesEnabled(),BuiltInRegistries.ENTITY_TYPE.get(id).getDescription().getString(),1);
        }).toList();
        sampledAreas=areas; sampledAt=now; revision=nextRevision; return rows;
    }
    private static boolean eligible(Mob mob, cn.or15.cargoverse.cargo.data.CargoDataSet data) {
        // Recognition is an opt-in projection; never serialize, remove, tick or mutate the entity here.
        return mob.isAlive() && !mob.isRemoved() && !mob.isPassenger() && !mob.isVehicle()
            && !mob.isLeashed() && !mob.isMultipartEntity() && mob.canChangeDimensions(levelOf(mob),levelOf(mob))
            && !mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
            && !mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.CAPTURING_NOT_SUPPORTED)
            && !mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED)
            && data.entityProperties(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())).isPresent();
    }
    private static ServerLevel levelOf(Mob mob) { return (ServerLevel)mob.level(); }
}
