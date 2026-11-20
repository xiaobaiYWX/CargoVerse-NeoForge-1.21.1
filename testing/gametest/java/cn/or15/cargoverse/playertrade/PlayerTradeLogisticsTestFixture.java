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
        var level=(ServerLevel)source.getLevel();var inventory=PlayerTradeInventory.at(source);if(inventory==null)return null;
        var entrance=target instanceof LogisticsTunnelEntranceBlockEntity e?e:null;
        if (entrance == null) {
            var members = target instanceof EnclosureCoreBlockEntity ? List.of(cn.or15.cargoverse.block.EnclosureCoreBlock.Part.BOTTOM_MIDDLE_LEFT.position(target.getBlockPos(),target.getBlockState().getValue(cn.or15.cargoverse.block.EnclosureCoreBlock.FACING))) : List.of(target.getBlockPos());
            search: for (var member : members) for (var d : Direction.Plane.HORIZONTAL) {
                if (!(target instanceof EnclosureCoreBlockEntity) || cn.or15.cargoverse.block.EnclosureCoreBlock.storageSocket(level.getBlockState(member),d))
                if (level.getBlockEntity(member.relative(d)) instanceof LogisticsTunnelEntranceBlockEntity e && e.storagePosition().equals(member)) { entrance = e; break search; }
            }
            if (entrance == null) search: for (int pass=0;pass<2;pass++) for(var member:members) for(var d:Direction.Plane.HORIZONTAL) {
                if(target instanceof EnclosureCoreBlockEntity&&!cn.or15.cargoverse.block.EnclosureCoreBlock.storageSocket(level.getBlockState(member),d))continue;
                var pos=member.relative(d);var state=level.getBlockState(pos);
                if(!state.isAir()&&!(pass==1&&state.is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())))continue;
                level.setBlock(pos,ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState().setValue(cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock.FACING,d),Block.UPDATE_ALL);
                entrance=(LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(pos);break search;
            }
        }
        if(entrance==null)return null;
        for (var d : Direction.values()) {
            if (level.getBlockEntity(entrance.getBlockPos().relative(d)) instanceof TunnelLinkerBlockEntity linker
                && linker.supportPosition().equals(entrance.getBlockPos()) && linker.targets(source.getBlockPos(),inventory.id())) return entrance;
        }
        // Prefer vertical mounting so the address marker never occupies a horizontal pipe port.
        for (var d : List.of(Direction.UP,Direction.DOWN,Direction.EAST,Direction.WEST,Direction.NORTH,Direction.SOUTH)) {
            var pos=entrance.getBlockPos().relative(d);
            if (!level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos,ModBlocks.TUNNEL_LINKER.get().defaultBlockState().setValue(cn.or15.cargoverse.block.TunnelLinkerBlock.FACING,d),Block.UPDATE_ALL);
            ((TunnelLinkerBlockEntity)level.getBlockEntity(pos)).configure(new cn.or15.cargoverse.item.TunnelLinkerItem.Target(level.dimension().location().toString(),source.getBlockPos(),inventory.id()));
            return entrance;
        }
        throw new IllegalStateException("No free mounting face for test linker");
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
