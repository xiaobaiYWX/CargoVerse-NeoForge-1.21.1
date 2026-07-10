package cn.or15.vstrade.blockentity;

import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.menu.TradePointTerminalMenu;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class TradePointTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private String instanceId = "";
    private String tradePointId = "cargoverse:default";
    private String tradePointDefinitionId = "cargoverse:default";

    public TradePointTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_TERMINAL.get(), pos, state);
    }

    public void open(ServerPlayer player) {
        ensureInstanceId();
        boolean adminMode = CaroverseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int resolvedProsperityLevel = 0;
        double resolvedActivity = 0.0D;
        if (this.level instanceof ServerLevel serverLevel) {
            resolvedProsperityLevel = (int) Math.floor(TradePointEconomyHelper.currentProsperity(serverLevel, effectiveTradePointId()));
            resolvedActivity = TradePointEconomyHelper.currentActivity(serverLevel, effectiveTradePointId());
        }
        final int prosperityLevel = resolvedProsperityLevel;
        final double activity = resolvedActivity;
        player.openMenu(this, buf -> TradePointTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.instanceId,
            this.tradePointId,
            this.tradePointDefinitionId,
            prosperityLevel,
            activity,
            adminMode
        ));
    }

    public void setConfig(String tradePointId, String tradePointDefinitionId) {
        this.tradePointId = normalize(tradePointId, 64);
        this.tradePointDefinitionId = normalize(tradePointDefinitionId, 256);
        if (this.tradePointId.isBlank()) {
            this.tradePointId = this.tradePointDefinitionId.isBlank() ? "cargoverse:default" : this.tradePointDefinitionId;
        }
        if (this.tradePointDefinitionId.isBlank()) {
            this.tradePointDefinitionId = this.tradePointId;
        }
        markUpdated();
    }

    public String effectiveTradePointId() {
        return this.tradePointId.isBlank() ? "cargoverse:default" : this.tradePointId;
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ensureInstanceId();
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("InstanceId", this.instanceId);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("TradePointDefinitionId", this.tradePointDefinitionId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.instanceId = normalize(tag.getString("InstanceId"), 64);
        this.tradePointId = normalize(tag.getString("TradePointId"), 64);
        this.tradePointDefinitionId = normalize(tag.getString("TradePointDefinitionId"), 256);
        if (this.tradePointId.isBlank()) {
            this.tradePointId = "cargoverse:default";
        }
        if (this.tradePointDefinitionId.isBlank()) {
            this.tradePointDefinitionId = this.tradePointId;
        }
        ensureInstanceId();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.trade_point_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TradePointTerminalMenu(containerId, inventory, this.worldPosition, this.instanceId, this.tradePointId, this.tradePointDefinitionId, 0, 0.0D, false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void ensureInstanceId() {
        if (this.instanceId == null || this.instanceId.isBlank()) {
            this.instanceId = UUID.randomUUID().toString();
            setChanged();
        }
    }

    private static String normalize(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }
}
