package cn.or15.cargoverse.playertrade;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureRegion;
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
import java.util.function.Function;
/** Explicit inventory projections; only mutations request physical route verification. */
public final class PlayerTradeStorageAccess {
    private record Storage<T>(BlockPos key, BlockPos entrance, T endpoint) {}
    private static <T> List<Storage<T>> storages(ServerLevel level, BlockPos origin, PlayerWarehouseType type, boolean transfer,
                                                Function<LogisticsTunnelEntranceBlockEntity, T> lookup) {
        if(!loaded(level,origin))return List.of();
        if(!TunnelNetworks.canAccessStorage(level.getBlockEntity(origin)))return List.of();
        var entries = transfer ? TunnelNetworks.reachableEntrances(level, origin) : TunnelNetworks.entrances(level, origin);
        if (entries.isEmpty()) return List.of();
        var seen = new HashSet<BlockPos>();
        var result = new ArrayList<Storage<T>>();
        int[] budget = {8192};
        for (var entry : entries) {
            // Reject other storage types before inspecting the native container or any multiblock members.
            var endpoint = lookup.apply(entry);
            if (endpoint == null) continue;
            var at = entry.attachedPosition();
            var state = level.getBlockState(at);
            var key = endpoint instanceof EnclosureCoreBlockEntity core ? core.getBlockPos() : at;
            if(type==PlayerWarehouseType.SOLID&&state.is(AllBlocks.ITEM_VAULT.get())||type==PlayerWarehouseType.LIQUID&&state.is(AllBlocks.FLUID_TANK.get())) {
                var shape=Shape.capture(level,at,type,budget);if(budget[0]<0)return List.of();if(shape==null)continue;key=shape.controller;
            } else if(type==PlayerWarehouseType.SOLID&&state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock
                &&state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE)!=net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                var other=at.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state));
                if(!loaded(level,other))continue;if(other.asLong()<key.asLong())key=other;
            }
            if(seen.add(key.immutable()))result.add(new Storage<>(key.immutable(), entry.getBlockPos(), endpoint));
        }
        return result;
    }
    public static List<IItemHandler> items(ServerLevel level,BlockPos origin,boolean transfer) {
        return itemProviders(level, origin, transfer).stream().map(TunnelItemStorage.Provider::handler).toList();
    }

    private static List<TunnelItemStorage.Provider> itemProviders(ServerLevel level, BlockPos origin, boolean transfer) {
        var result = new ArrayList<TunnelItemStorage.Provider>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<IItemHandler, Boolean>());
        long slots = 0;
        for (var storage : storages(level, origin, PlayerWarehouseType.SOLID, transfer, LogisticsTunnelEntranceBlockEntity::itemStorage)) {
            var handler = storage.endpoint();
            int slotCount = handler.getSlots();
            if (slotCount < 0 || !seen.add(handler)) continue;
            slots += slotCount;
            if (slots > 16384) return List.of();
            result.add(new TunnelItemStorage.Provider(handler, storage.entrance()));
        }
        return List.copyOf(result);
    }
    public static IItemHandler itemStorageForTransfer(ServerLevel level, BlockPos origin) {
        return new TunnelItemStorage(itemProviders(level, origin, true), level, origin);
    }
    public static List<IFluidHandler> fluids(ServerLevel level,BlockPos origin,boolean transfer) {
        var result=new ArrayList<IFluidHandler>();var seen=Collections.newSetFromMap(new IdentityHashMap<IFluidHandler,Boolean>());long tanks=0;
        for (var storage : storages(level, origin, PlayerWarehouseType.LIQUID, transfer, LogisticsTunnelEntranceBlockEntity::fluidStorage)) {
            var handler = storage.endpoint();
            if (handler.getTanks() < 0 || !seen.add(handler)) continue;
            tanks+=handler.getTanks();if(tanks>4096)return List.of();result.add(handler);
        }
        return List.copyOf(result);
    }
    public static List<BlockEntity> resolve(ServerLevel level,BlockPos origin,PlayerWarehouseType type){return resolve(level,origin,type,false);}
    public static List<BlockEntity> resolve(ServerLevel level,BlockPos origin,PlayerWarehouseType type,boolean transfer) {
        List<? extends Storage<?>> endpoints = switch (type) {
            case SOLID -> storages(level, origin, type, transfer, LogisticsTunnelEntranceBlockEntity::itemStorage);
            case LIQUID -> storages(level, origin, type, transfer, LogisticsTunnelEntranceBlockEntity::fluidStorage);
            case LIVING -> storages(level, origin, type, transfer, LogisticsTunnelEntranceBlockEntity::enclosureStorage);
        };
        var result = new ArrayList<BlockEntity>();
        for (var entry : endpoints) {
            var entity = entry.endpoint() instanceof EnclosureCoreBlockEntity core ? core : level.getBlockEntity(entry.key());
            if (entity != null) result.add(entity);
        }
        return List.copyOf(result);
    }

    public record EnclosureStorage(EnclosureCoreBlockEntity core, EnclosureRegion region) {}

    public static List<EnclosureStorage> enclosures(ServerLevel level, BlockPos origin, boolean transfer) {
        var result = new ArrayList<EnclosureStorage>();
        for (var entry : storages(level, origin, PlayerWarehouseType.LIVING, transfer, LogisticsTunnelEntranceBlockEntity::enclosureStorage)) {
            var core = entry.endpoint();
            var region = core.region();
            if (region != null && enclosureChunksLoaded(level, region)) result.add(new EnclosureStorage(core, region));
        }
        return List.copyOf(result);
    }

    private static boolean enclosureChunksLoaded(ServerLevel level, EnclosureRegion region) {
        var bounds = region.bounds();
        for (int x = ((int) Math.floor(bounds.minX)) >> 4; x <= (((int) Math.ceil(bounds.maxX) - 1) >> 4); x++)
            for (int z = ((int) Math.floor(bounds.minZ)) >> 4; z <= (((int) Math.ceil(bounds.maxZ) - 1) >> 4); z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    private static boolean memberHasStorage(ServerLevel level, BlockPos pos, PlayerWarehouseType type) {
        return switch (type) {
            case SOLID -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP) != null;
            case LIQUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP) != null;
            case LIVING -> false;
        };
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
                || !memberHasStorage(level, anchor, type)) return null;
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
                if (!loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos) || !memberHasStorage(level, pos, type)) return null;
                var member = level.getBlockEntity(pos);
                BlockPos controller = member instanceof ItemVaultBlockEntity vault ? vault.getController()
                    : member instanceof FluidTankBlockEntity tank ? tank.getController() : null;
                if (!root.equals(controller)) return null;
            }
            return shape;
        }
    }
}
