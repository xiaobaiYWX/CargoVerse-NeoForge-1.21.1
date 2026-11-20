package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import java.util.*;
/** Explicit inventory projections; only mutations request physical route verification. */
public final class PlayerTradeStorageAccess {
    private record Storage(BlockPos key,LogisticsTunnelEntranceBlockEntity entrance) {}
    private static List<Storage> storages(ServerLevel level,BlockPos origin,PlayerWarehouseType type,boolean transfer) {
        if(!loaded(level,origin))return List.of();
        var inventory=PlayerTradeInventory.at(level.getBlockEntity(origin));if(inventory==null)return List.of();
        var entries=TunnelStorageLinks.get(level).entrances(level,origin,inventory.id());
        Set<BlockPos> reachable=null;
        if(transfer) {
            var network=PlayerTradeLogisticsNetwork.get(level);network.reachable(level,origin);network.tick(level);
            reachable=new HashSet<>(network.reachable(level,origin));
        }
        var seen=new HashSet<BlockPos>();var result=new ArrayList<Storage>();int[] budget={8192};
        for(var entry:entries) {
            if(transfer&&!reachable.contains(entry.getBlockPos()))continue;
            var at=entry.storagePosition();if(!loaded(level,at)||!PlayerTradeFacilityAccess.isStatic(level,at))continue;
            var state=level.getBlockState(at);var key=at;
            if(type==PlayerWarehouseType.LIVING&&!cn.or15.cargoverse.block.EnclosureCoreBlock.storageSocket(state,
                entry.getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING)))continue;
            if(type==PlayerWarehouseType.SOLID&&state.is(AllBlocks.ITEM_VAULT.get())||type==PlayerWarehouseType.LIQUID&&state.is(AllBlocks.FLUID_TANK.get())) {
                var shape=Shape.capture(level,at,type,budget);if(budget[0]<0)return List.of();if(shape==null)continue;key=shape.controller;
            } else if(type==PlayerWarehouseType.SOLID&&state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                &&state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                var other=at.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state));
                if(!loaded(level,other))continue;if(other.asLong()<key.asLong())key=other;
            }
            if(seen.add(key.immutable()))result.add(new Storage(key.immutable(),entry));
        }
        return result;
    }
    public static List<IItemHandler> items(ServerLevel level,BlockPos origin,boolean transfer) {
        var result=new ArrayList<IItemHandler>();var seen=Collections.newSetFromMap(new IdentityHashMap<IItemHandler,Boolean>());long slots=0;
        for(var storage:storages(level,origin,PlayerWarehouseType.SOLID,transfer)) {
            var entry=storage.entrance;var handler=level.getCapability(Capabilities.ItemHandler.BLOCK,entry.storagePosition(),entry.getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING));
            if(handler==null||handler.getSlots()<0||!seen.add(handler))continue;
            slots+=handler.getSlots();if(slots>16384)return List.of();result.add(handler);
        }
        return List.copyOf(result);
    }
    public static List<IFluidHandler> fluids(ServerLevel level,BlockPos origin,boolean transfer) {
        var result=new ArrayList<IFluidHandler>();var seen=Collections.newSetFromMap(new IdentityHashMap<IFluidHandler,Boolean>());long tanks=0;
        for(var storage:storages(level,origin,PlayerWarehouseType.LIQUID,transfer)) {
            var entry=storage.entrance;var at=entry.storagePosition();
            var handler=level.getCapability(Capabilities.FluidHandler.BLOCK,at,entry.getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING));
            if(handler==null||handler.getTanks()<0||!seen.add(handler))continue;
            tanks+=handler.getTanks();if(tanks>4096)return List.of();result.add(handler);
        }
        return List.copyOf(result);
    }
    public static List<BlockEntity> resolve(ServerLevel level,BlockPos origin,PlayerWarehouseType type){return resolve(level,origin,type,false);}
    public static List<BlockEntity> resolve(ServerLevel level,BlockPos origin,PlayerWarehouseType type,boolean transfer) {
        var result=new LinkedHashSet<BlockEntity>();
        for(var storage:storages(level,origin,type,transfer)) {
            var entry=storage.entrance;var at=entry.storagePosition();var side=entry.getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING);
            if(type==PlayerWarehouseType.SOLID&&level.getCapability(Capabilities.ItemHandler.BLOCK,at,side)==null
                ||type==PlayerWarehouseType.LIQUID&&level.getCapability(Capabilities.FluidHandler.BLOCK,at,side)==null)continue;
            var entity=type==PlayerWarehouseType.LIVING?PlayerTradeLogisticsEndpoints.resolve(level,at):level.getBlockEntity(storage.key);
            if(entity!=null&&(type!=PlayerWarehouseType.LIVING||entity instanceof cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity))result.add(entity);
        }
        return List.copyOf(result);
    }
    public static PlayerWarehouseType typeAt(ServerLevel level,BlockPos pos) {
        if(!loaded(level,pos))return null;
        if(level.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.UP)!=null)return PlayerWarehouseType.SOLID;
        if(level.getCapability(Capabilities.FluidHandler.BLOCK,pos,Direction.UP)!=null)return PlayerWarehouseType.LIQUID;
        return null;
    }
    private static boolean loaded(ServerLevel level,BlockPos pos){return PlayerTradeLogisticsEndpoints.loaded(level,pos);}
    private record Shape(BlockPos controller, BlockPos maximum) {
        boolean contains(BlockPos pos) {
            return pos.getX() >= controller.getX() && pos.getX() <= maximum.getX()
                && pos.getY() >= controller.getY() && pos.getY() <= maximum.getY()
                && pos.getZ() >= controller.getZ() && pos.getZ() <= maximum.getZ();
        }
        static Shape capture(ServerLevel level, BlockPos anchor, PlayerWarehouseType type,int[] budget) {
            if (!loaded(level, anchor) || !PlayerTradeFacilityAccess.isStatic(level, anchor)
                || typeAt(level, anchor) != type) return null;
            BlockPos root;
            if (type == PlayerWarehouseType.SOLID && level.getBlockEntity(anchor) instanceof ItemVaultBlockEntity part)
                root = part.getController();
            else if (type == PlayerWarehouseType.LIQUID && level.getBlockEntity(anchor) instanceof FluidTankBlockEntity part)
                root = part.getController();
            else return null;
            if (root == null || !loaded(level, root) || !PlayerTradeFacilityAccess.isStatic(level, root)) return null;
            BlockPos maximum;
            if (type == PlayerWarehouseType.SOLID && level.getBlockEntity(root) instanceof ItemVaultBlockEntity vault) {
                int width = vault.getWidth(), length = vault.getHeight();
                Direction.Axis axis = vault.getMainConnectionAxis();
                if (width < 1 || width > 3 || length < 1 || length > width * 3 || axis == Direction.Axis.Y) return null;
                maximum = root.offset(axis == Direction.Axis.X ? length - 1 : width - 1,
                    width - 1, axis == Direction.Axis.Z ? length - 1 : width - 1);
            } else if (type == PlayerWarehouseType.LIQUID && level.getBlockEntity(root) instanceof FluidTankBlockEntity tank) {
                int width = tank.getWidth(), height = tank.getHeight();
                if (width < 1 || width > tank.getMaxWidth() || height < 1
                    || height > tank.getMaxLength(Direction.Axis.Y, width) || !tank.hasTank()) return null;
                maximum = root.offset(width - 1, height - 1, width - 1);
            } else return null;
            var shape = new Shape(root.immutable(), maximum);
            if (!shape.contains(anchor)) return null;
            for (BlockPos pos : BlockPos.betweenClosed(root, maximum)) {
                if(--budget[0]<0)return null;
                if (!loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos) || typeAt(level, pos) != type) return null;
                var member = level.getBlockEntity(pos);
                BlockPos controller = member instanceof ItemVaultBlockEntity vault ? vault.getController()
                    : member instanceof FluidTankBlockEntity tank ? tank.getController() : null;
                if (!root.equals(controller)) return null;
            }
            return shape;
        }
    }
}
