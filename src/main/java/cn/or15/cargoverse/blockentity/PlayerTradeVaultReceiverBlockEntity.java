package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registry.ModBlockEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stable storage binding point. Never owns contents, copies Create controllers or projects coordinates. */
public final class PlayerTradeVaultReceiverBlockEntity extends BlockEntity implements PlayerTradePointBoundComponent {
    private UUID coreId;
    private UUID ownerId;
    public PlayerTradeVaultReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_VAULT_RECEIVER.get(), pos, state);
    }
    @Override public PlayerTradePointComponentType componentType() { return PlayerTradePointComponentType.VAULT_RECEIVER; }
    @Override public UUID tradePointId() { return coreId; }
    @Override public UUID ownerId() { return ownerId; }
    public BlockPos storagePosition() { return worldPosition.relative(getBlockState().getValue(PlayerTradeVaultReceiverBlock.FACING).getOpposite()); }
    public PlayerTradeStorageSavedData.Binding storageBinding(ServerLevel server) {
        return new PlayerTradeStorageSavedData.Binding(server.dimension().location().toString(), worldPosition,
            storagePosition(), PlayerTradeStorageSavedData.typeAt(server, storagePosition()));
    }
    public String bindingRejection(PlayerTradePointBlockEntity core) {
        return level instanceof ServerLevel server && core != null
            ? PlayerTradeStorageSavedData.get(server).rejection(server, core.tradePointId(), storageBinding(server))
            : "vault_unavailable";
    }
    public boolean bindTo(PlayerTradePointBlockEntity core) {
        if (!(level instanceof ServerLevel server) || coreId != null || core == null || !core.isAvailable()
            || isRemoved() || server.getBlockEntity(worldPosition) != this
            || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            || !getBlockState().canSurvive(server, worldPosition)
            || !bindingRejection(core).isEmpty()
            || !core.bindComponent(componentType(), worldPosition)) return false;
        var binding = storageBinding(server);
        if (!PlayerTradeStorageSavedData.get(server).bind(server, core.tradePointId(), binding)) {
            core.unbindComponent(componentType(), worldPosition);
            return false;
        }
        coreId = core.tradePointId(); ownerId = core.ownerId(); changed(); return true;
    }
    public void unbind() {
        if (!(level instanceof ServerLevel server) || coreId == null) return;
        var core = PlayerTradePointSavedData.get(server).resolve(server, coreId);
        if (core != null) core.unbindComponent(componentType(), worldPosition);
        clearBindingFromCore(coreId);
    }
    public void clearBindingFromCore(UUID expected) {
        if (expected == null || !expected.equals(coreId)) return;
        if (level instanceof ServerLevel server) {
            var data = PlayerTradeStorageSavedData.get(server);
            data.unbind(coreId, worldPosition);
        }
        coreId = null; ownerId = null; changed();
    }
    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server
            && server.getBlockState(worldPosition).getBlock() instanceof PlayerTradeVaultReceiverBlock) {
            boolean lit = coreId != null;
            var current = server.getBlockState(worldPosition);
            if (current.getValue(PlayerTradeVaultReceiverBlock.BOUND) != lit)
                server.setBlock(worldPosition, current.setValue(PlayerTradeVaultReceiverBlock.BOUND, lit), Block.UPDATE_CLIENTS);
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && PlayerTradeFacilityAccess.isStatic(level, worldPosition)) {
            if (coreId != null && !hasRegisteredBinding(server)) clearBindingFromCore(coreId);
            else changed();
        }
    }
    public static void serverTick(Level level, BlockPos pos, BlockState state, PlayerTradeVaultReceiverBlockEntity receiver) {
        if (!(level instanceof ServerLevel server) || (level.getGameTime() + pos.asLong()) % 20 != 0
            || !PlayerTradeFacilityAccess.isStatic(level, pos) || receiver.coreId == null) return;
        if (!receiver.hasRegisteredBinding(server)) receiver.clearBindingFromCore(receiver.coreId);
    }
    private boolean hasRegisteredBinding(ServerLevel server) {
        var binding = PlayerTradeStorageSavedData.get(server).binding(coreId, worldPosition);
        return PlayerTradePointSavedData.get(server).contains(coreId)
            && binding != null && worldPosition.equals(binding.receiver());
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (coreId != null) tag.putUUID("Core", coreId);
        if (ownerId != null) tag.putUUID("Owner", ownerId);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        coreId = tag.hasUUID("Core") ? tag.getUUID("Core") : null;
        ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
