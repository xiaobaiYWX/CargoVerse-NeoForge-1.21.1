package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** One frequency-bearing adapter for either a terminal or native storage. */
public final class LogisticsTunnelEntranceBlockEntity extends BlockEntity {
    private UUID networkId=UUID.randomUUID();
    private boolean refreshPending=true;
    private BlockCapabilityCache<IItemHandler, Direction> itemCache;
    private BlockCapabilityCache<IFluidHandler, Direction> fluidCache;
    public LogisticsTunnelEntranceBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.LOGISTICS_TUNNEL_ENTRANCE.get(),pos,state); }
    public UUID networkId() { return networkId; }
    public BlockPos attachedPosition() { return worldPosition.relative(getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING).getOpposite()); }
    /** Queries only the requested storage type on the face touching this entrance. */
    public boolean supportsStorage(PlayerWarehouseType type) {
        return switch (type) {
            case SOLID -> itemStorage() != null;
            case LIQUID -> fluidStorage() != null;
            case LIVING -> enclosureStorage() != null;
        };
    }

    public IItemHandler itemStorage() {
        var pos = attachedPosition();
        if (!(level instanceof ServerLevel server) || !canReadStorage(server, pos)) return null;
        var face = getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING);
        if (itemCache == null || itemCache.context() != face)
            itemCache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server, pos, face);
        return itemCache.getCapability();
    }

    public IFluidHandler fluidStorage() {
        var pos = attachedPosition();
        if (!(level instanceof ServerLevel server) || !canReadStorage(server, pos)) return null;
        var face = getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING);
        if (fluidCache == null || fluidCache.context() != face)
            fluidCache = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, server, pos, face);
        return fluidCache.getCapability();
    }

    public EnclosureCoreBlockEntity enclosureStorage() {
        var pos = attachedPosition();
        if (!(level instanceof ServerLevel server) || !canReadStorage(server, pos)) return null;
        var face = getBlockState().getValue(LogisticsTunnelEntranceBlock.FACING);
        if (!EnclosureCoreBlock.storageSocket(server.getBlockState(pos), face)) return null;
        return PlayerTradeLogisticsEndpoints.resolve(server, pos) instanceof EnclosureCoreBlockEntity core ? core : null;
    }

    private boolean canReadStorage(ServerLevel server, BlockPos pos) {
        return !isRemoved() && PlayerTradeLogisticsEndpoints.loaded(server, pos)
            && PlayerTradeFacilityAccess.isStatic(server, pos);
    }

    public void configure(UUID frequency) {
        networkId=java.util.Objects.requireNonNull(frequency);
        if(level instanceof ServerLevel server) {
            TunnelNetworks.register(server,worldPosition,networkId);setChanged();
            server.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
        }
    }
    @Override public void onLoad() {
        super.onLoad();refreshPending=true;
        itemCache = null;
        fluidCache = null;
        // Registration never queries the loading chunk or neighbours.
        if(level instanceof ServerLevel server)TunnelNetworks.register(server,worldPosition,networkId);
    }
    public void tick() { if(refreshPending) { refreshPending=false;refreshConnection();setChanged(); } }
    public void refreshConnection() {
        if(level instanceof ServerLevel server&&!getBlockState().getValue(LogisticsTunnelEntranceBlock.BOUND))
            server.setBlock(worldPosition,getBlockState().setValue(LogisticsTunnelEntranceBlock.BOUND,true),Block.UPDATE_CLIENTS);
    }
    public void removed() { if(level instanceof ServerLevel server)TunnelNetworks.remove(server,worldPosition); }
    @Override public void setRemoved() { removed();super.setRemoved(); }
    @Override public void onChunkUnloaded() { removed();super.onChunkUnloaded(); }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);tag.putUUID("NetworkId",networkId);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);networkId=tag.hasUUID("NetworkId")?tag.getUUID("NetworkId"):UUID.randomUUID();refreshPending=true;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { var tag=super.getUpdateTag(registries);tag.putUUID("NetworkId",networkId);return tag; }
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
