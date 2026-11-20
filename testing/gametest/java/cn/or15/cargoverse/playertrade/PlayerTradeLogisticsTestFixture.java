package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.blockentity.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import cn.or15.cargoverse.registry.ModBlocks;
import java.util.*;
/** Explicit station binding and real physical pipes. Station identity never authorizes a route. */
public final class PlayerTradeLogisticsTestFixture {
    private static final Map<net.minecraft.server.MinecraftServer,Map<UUID,List<BlockEntity>>> SETUPS=new WeakHashMap<>();
    private static final Map<net.minecraft.server.MinecraftServer,Set<LogisticsTunnelEntranceBlockEntity>> ENTRANCES=new WeakHashMap<>();
    public static boolean connect(BlockEntity entity,PlayerTradePointBlockEntity core) {
        if(!(entity.getLevel() instanceof ServerLevel level))return false;
        if(entity instanceof PlayerTradePointBoundComponent c && !(c.tradePointId()!=null?c.tradePointId().equals(core.tradePointId()):c.bindTo(core)))return false;
        var devices=SETUPS.computeIfAbsent(level.getServer(),k->new HashMap<>()).computeIfAbsent(core.tradePointId(),k->new ArrayList<>());
        if(!devices.contains(entity))devices.add(entity);
        record Pair(BlockEntity source,BlockEntity target){}
        var pairs=new ArrayList<Pair>();
        for(var source:devices) if(source instanceof PlayerCargoTerminalBlockEntity || source instanceof PlayerTradePointAuxiliaryBlockEntity aux&&aux.isWarehouseTerminal())
            for(var target:devices)if(target instanceof LogisticsTunnelEntranceBlockEntity||target instanceof EnclosureCoreBlockEntity){var inlet=address(source,target);if(inlet!=null)pairs.add(new Pair(source,inlet));}
        for(var pair:pairs)link(pair.source,pair.target);
        for(var device:devices)if(device instanceof PlayerCargoTerminalBlockEntity terminal)terminal.inventory().connectedWarehouses();else if(device instanceof PlayerTradePointAuxiliaryBlockEntity aux&&aux.isWarehouseTerminal())aux.inventory().connectedWarehouses();
        PlayerTradeLogisticsNetwork.get(level).tick(level);
        return true;
    }
    private static Set<BlockPos> ports(BlockEntity device) {
        var result=new LinkedHashSet<BlockPos>();var level=device.getLevel();
        if(!(device instanceof LogisticsTunnelEntranceBlockEntity))device=entrance(device);
        if(device==null)return result;
        for(var member:PlayerTradeLogisticsEndpoints.members(device.getBlockPos(),device.getBlockState()))for(var d:Direction.Plane.HORIZONTAL)
            if(PlayerTradeLogisticsEndpoints.connects(level.getBlockState(member),d))result.add(member.relative(d));
        return result;
    }
    public static boolean link(BlockEntity source,BlockEntity target) {
        var level=(ServerLevel)source.getLevel();
        target=address(source,target);if(target==null)return false;
        var starts=ports(source);var goals=ports(target);
        var queue=new ArrayDeque<BlockPos>();var previous=new HashMap<BlockPos,BlockPos>();var distance=new HashMap<BlockPos,Integer>();
        for(var p:starts){queue.add(p);distance.put(p,1);}
        while(!queue.isEmpty()&&distance.size()<4096) {
            var p=queue.removeFirst();if(!PlayerTradeLogisticsEndpoints.loaded(level,p))continue;
            var state=level.getBlockState(p);if(!state.isAir()&&!state.is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get()))continue;
            if(goals.contains(p)) {
                for(var at=p;at!=null;at=previous.get(at))level.setBlock(at,ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(),Block.UPDATE_ALL);
                var pieces=new ArrayList<BlockPos>();for(var at=p;at!=null;at=previous.get(at))pieces.add(at);
                for(int pass=0;pass<3;pass++)for(var at:pieces) {
                    var current=level.getBlockState(at);var next=PlayerTradeTunnelConnections.calculate(level,at,current.getValue(cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock.SHAPE));
                    if(next!=current.getValue(cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock.SHAPE))level.setBlock(at,current.setValue(cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock.SHAPE,next),Block.UPDATE_ALL);
                }
                PlayerTradeLogisticsNetwork.get(level).changed(level,p);return true;
            }
            if(distance.get(p)>=cn.or15.cargoverse.config.CargoVerseConfig.playerTradeLogisticsRange.get())continue;
            for(var d:Direction.Plane.HORIZONTAL){var n=p.relative(d);if(distance.containsKey(n))continue;distance.put(n,distance.get(p)+1);previous.put(n,p);queue.addLast(n);}
        }
        return false;
    }
    public static BlockEntity address(BlockEntity source,BlockEntity target) {
        var level=(ServerLevel)source.getLevel();if(!TunnelNetworks.canAccessStorage(source))return null;
        var from=entrance(source);var to=entrance(target);if(from==null||to==null)return null;
        // Fixture groups merge by copying a frequency; no terminal addresses or extra linker blocks.
        var entries=ENTRANCES.computeIfAbsent(level.getServer(),ignored->new LinkedHashSet<>());
        entries.removeIf(BlockEntity::isRemoved);entries.add(from);entries.add(to);
        var old=from.networkId();var frequency=to.networkId();
        for(var entry:entries)if(entry.getLevel()==level&&(entry.networkId().equals(old)||entry.networkId().equals(frequency)))entry.configure(frequency);
        return to;
    }
    public static LogisticsTunnelEntranceBlockEntity entrance(BlockEntity device) {
        if(device instanceof LogisticsTunnelEntranceBlockEntity entrance)return entrance;
        var level=(ServerLevel)device.getLevel();boolean socket=TunnelNetworks.canAccessStorage(device)||device instanceof EnclosureCoreBlockEntity;
        var members=socket?PlayerTradeLogisticsEndpoints.members(device.getBlockPos(),device.getBlockState()):List.of(device.getBlockPos());
        // Reuse an adapter before replacing an old pipe at the painted mounting position.
        for(int pass=0;pass<3;pass++)for(var member:members)for(var direction:Direction.Plane.HORIZONTAL) {
            if(socket&&!PlayerTradeLogisticsEndpoints.mountsEntrance(level.getBlockState(member),direction))continue;
            var pos=member.relative(direction);var state=level.getBlockState(pos);
            if(level.getBlockEntity(pos) instanceof LogisticsTunnelEntranceBlockEntity existing
                &&existing.attachedPosition().equals(member))return existing;
            if(pass==0||!state.isAir()&&!(pass==2&&state.is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())))continue;
            level.setBlock(pos,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState().setValue(cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock.FACING,direction),Block.UPDATE_ALL);
            return (LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(pos);
        }
        return null;
    }
    public static PlayerTradeInventory inventory(PlayerTradePointBlockEntity core) {
        var level=(ServerLevel)core.getLevel();
        var list=SETUPS.computeIfAbsent(level.getServer(),k->new HashMap<>()).computeIfAbsent(core.tradePointId(),k->new ArrayList<>());
        for(var device:list){var inventory=PlayerTradeInventory.at(device);if(inventory!=null)return inventory;}
        var pos=core.getBlockPos().offset(8,0,14);var block=ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);block.setPlacedBy(level,pos,state,null,net.minecraft.world.item.ItemStack.EMPTY);
        var device=(PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(pos);connect(device,core);return device.inventory();
    }
    public static void disconnect(BlockEntity entity) {if(entity instanceof PlayerTradePointBoundComponent c&&entity.getLevel() instanceof ServerLevel level){var core=PlayerTradePointSavedData.get(level).resolve(level,c.tradePointId());if(core!=null)disconnect(entity,core);}}
    public static void disconnect(BlockEntity entity,PlayerTradePointBlockEntity core) {if(entity instanceof PlayerTradePointBoundComponent c){core.unbindComponent(c.componentType(),entity.getBlockPos());c.clearBindingFromCore(core.tradePointId());}}
}
