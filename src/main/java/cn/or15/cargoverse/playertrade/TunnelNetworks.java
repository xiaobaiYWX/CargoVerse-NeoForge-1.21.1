package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.blockentity.AutomaticCargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;

/** Loaded entrance index only. The frequency is owned by each entrance, not duplicated in SavedData. */
public final class TunnelNetworks {
    private static final Map<ServerLevel,Index> INDEXES=new WeakHashMap<>();
    private static final class Index {
        final Map<BlockPos,UUID> entrances=new HashMap<>();
        final Map<UUID,Set<BlockPos>> networks=new HashMap<>();
    }
    public static void register(ServerLevel level,BlockPos pos,UUID frequency) {
        var index=INDEXES.computeIfAbsent(level,ignored->new Index());
        if(frequency.equals(index.entrances.get(pos)))return;
        unindex(index,pos);
        pos=pos.immutable();index.entrances.put(pos,frequency);
        index.networks.computeIfAbsent(frequency,ignored->new LinkedHashSet<>()).add(pos);
        PlayerTradeLogisticsNetwork.get(level).changed(level,pos);
    }
    public static void remove(ServerLevel level,BlockPos pos) {
        var index=INDEXES.get(level);
        if (index != null && unindex(index, pos)) PlayerTradeLogisticsNetwork.get(level).changed(level,pos);
    }

    private static boolean unindex(Index index, BlockPos pos) {
        var old = index.entrances.remove(pos);
        if (old == null) return false;
        var positions = index.networks.get(old);
        positions.remove(pos);
        if (positions.isEmpty()) index.networks.remove(old);
        return true;
    }
    static boolean canAccessStorage(BlockEntity device) {
        return PlayerTradeInventory.at(device) != null
            || device instanceof AutomaticCargoUnloaderBlockEntity machine && machine.isStructureValid();
    }

    /** The painted terminal socket accepts an entrance; it is no longer a direct pipe port. */
    public static List<LogisticsTunnelEntranceBlockEntity> terminalEntrances(ServerLevel level,BlockPos terminal) {
        if(!PlayerTradeLogisticsEndpoints.loaded(level,terminal)||!PlayerTradeFacilityAccess.isStatic(level,terminal)
            ||!canAccessStorage(level.getBlockEntity(terminal)))return List.of();
        var result=new ArrayList<LogisticsTunnelEntranceBlockEntity>();
        for(var member:PlayerTradeLogisticsEndpoints.members(terminal,level.getBlockState(terminal))) {
            if(!PlayerTradeLogisticsEndpoints.loaded(level,member))continue;
            var state=level.getBlockState(member);
            for(var direction:Direction.Plane.HORIZONTAL) {
                if(!PlayerTradeLogisticsEndpoints.mountsEntrance(state,direction)
                    ||!PlayerTradeLogisticsEndpoints.controller(member,state).equals(terminal))continue;
                var pos=member.relative(direction);
                if(PlayerTradeLogisticsEndpoints.loaded(level,pos)&&PlayerTradeFacilityAccess.isStatic(level,pos)
                    &&level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity entrance
                    &&entrance.getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING)==direction)result.add(entrance);
            }
        }
        return List.copyOf(result);
    }
    /** Browsing uses loaded same-frequency entrances; mutations additionally require a physical route. */
    public static List<LogisticsTunnelEntranceBlockEntity> entrances(ServerLevel level,BlockPos terminal) {
        var index=INDEXES.get(level);if(index==null)return List.of();
        var positions=new LinkedHashSet<BlockPos>();var frequencies=new HashSet<UUID>();
        for(var entrance:terminalEntrances(level,terminal))frequencies.add(entrance.networkId());
        for(var frequency:frequencies) {
            positions.addAll(index.networks.getOrDefault(frequency,Set.of()));
            if(positions.size()>PlayerTradeLogisticsNetwork.MAX_ENDPOINTS)return List.of();
        }
        return loadedEntrances(level, positions);
    }

    /** A real transfer examines only the matching entrances found by physical path verification. */
    static List<LogisticsTunnelEntranceBlockEntity> reachableEntrances(ServerLevel level, BlockPos terminal) {
        return loadedEntrances(level, PlayerTradeLogisticsNetwork.get(level).reachableForTransfer(level, terminal));
    }

    private static List<LogisticsTunnelEntranceBlockEntity> loadedEntrances(ServerLevel level, Collection<BlockPos> positions) {
        var result = new ArrayList<LogisticsTunnelEntranceBlockEntity>();
        for (var pos : positions) {
            if (PlayerTradeLogisticsEndpoints.loaded(level, pos) && PlayerTradeFacilityAccess.isStatic(level, pos)
                && level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity entrance) result.add(entrance);
        }
        result.sort(Comparator.comparingLong(entrance -> entrance.getBlockPos().asLong()));
        return List.copyOf(result);
    }
    private TunnelNetworks() {}
}
