package cn.or15.cargoverse.playertrade;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.blockentity.TunnelLinkerBlockEntity;

/** Explicit addresses, independent of topology. Loading this index never reads a chunk. */
public final class TunnelStorageLinks extends SavedData {
    private record Device(BlockPos pos, UUID id) {}
    private final Map<BlockPos,Device> linkers=new HashMap<>();
    private final Map<Device,Set<BlockPos>> devices=new HashMap<>();
    public static TunnelStorageLinks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(TunnelStorageLinks::new,TunnelStorageLinks::load),"cargoverse_tunnel_storage_links");
    }
    private static TunnelStorageLinks load(CompoundTag tag,HolderLookup.Provider registries) {
        var result=new TunnelStorageLinks();var list=tag.getList("Links",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(list.size(),65536);i++) {
            var row=list.getCompound(i);if(row.hasUUID("Id") && row.contains("Linker", Tag.TAG_LONG))result.put(BlockPos.of(row.getLong("Linker")),BlockPos.of(row.getLong("Terminal")),row.getUUID("Id"));
        }
        return result;
    }
    public void remove(BlockPos pos) {
        var old=linkers.remove(pos);if(old==null)return;
        var set=devices.get(old);set.remove(pos);if(set.isEmpty())devices.remove(old);setDirty();
    }
    public void put(BlockPos pos,BlockPos terminal,UUID id) {
        var device=new Device(terminal.immutable(),id);
        if(device.equals(linkers.get(pos)))return;
        remove(pos);if(linkers.size()>=65536)throw new IllegalStateException("Tunnel link index budget exceeded");
        linkers.put(pos.immutable(),device);devices.computeIfAbsent(device,k->new LinkedHashSet<>()).add(pos.immutable());setDirty();
    }
    public List<LogisticsTunnelEntranceBlockEntity> entrances(ServerLevel level,BlockPos terminal,UUID id) {
        var positions=devices.getOrDefault(new Device(terminal,id),Set.of());
        if(positions.size()>PlayerTradeLogisticsNetwork.MAX_ENDPOINTS)return List.of();
        var result=new LinkedHashMap<BlockPos,LogisticsTunnelEntranceBlockEntity>();
        for(var pos:positions) {
            if(!PlayerTradeLogisticsEndpoints.loaded(level,pos)||!PlayerTradeFacilityAccess.isStatic(level,pos))continue;
            if(level.getBlockEntity(pos) instanceof TunnelLinkerBlockEntity linker && linker.targets(terminal,id)) {
                var entrance = linker.entrance();
                if (entrance != null && PlayerTradeFacilityAccess.isStatic(level, entrance.getBlockPos())) result.put(entrance.getBlockPos(), entrance);
            }
        }
        return result.values().stream().sorted(Comparator.comparingLong(e -> e.getBlockPos().asLong())).toList();
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries) {
        var list=new ListTag();linkers.forEach((pos,device)->{var row=new CompoundTag();row.putLong("Linker",pos.asLong());row.putLong("Terminal",device.pos.asLong());row.putUUID("Id",device.id);list.add(row);});tag.put("Links",list);return tag;
    }
}
