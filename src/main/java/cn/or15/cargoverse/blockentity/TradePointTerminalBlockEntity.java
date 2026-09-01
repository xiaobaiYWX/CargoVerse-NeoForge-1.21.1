package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointRegistrationAnchor;
import cn.or15.cargoverse.trade.TradePointSnapshotFactory;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointStructureInstanceSavedData;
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

public class TradePointTerminalBlockEntity extends BlockEntity
    implements MenuProvider, TradePointRegistrationAnchor {
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";
    private String instanceId = "";
    private String tradePointId = "";
    private String tradePointDefinitionId = TradePointIds.DEFAULT;

    public TradePointTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TRADE_POINT_TERMINAL.get(), pos, state);
    }

    public void open(ServerPlayer player) {
        ensureIds();
        registerDefinition();
        boolean adminMode = CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        TradePointSnapshot snapshot = TradePointSnapshot.empty(this.tradePointDefinitionId, 0, 0.0D);
        if (this.level instanceof ServerLevel serverLevel) {
            snapshot = TradePointSnapshotFactory.create(serverLevel, effectiveTradePointId());
        }
        final TradePointSnapshot finalSnapshot = snapshot;
        player.openMenu(this, buf -> TradePointTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.tradePointId,
            this.tradePointDefinitionId,
            finalSnapshot,
            adminMode
        ));
    }

    public void setConfig(String tradePointDefinitionId) {
        ensureIds();
        this.tradePointDefinitionId = normalize(tradePointDefinitionId, 256);
        if (this.tradePointDefinitionId.isBlank()) {
            this.tradePointDefinitionId = TradePointIds.DEFAULT;
        }
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointStructureInstanceSavedData.get(serverLevel)
                .updateDefinition(effectiveTradePointId(), this.tradePointDefinitionId);
        }
        registerDefinition();
        markUpdated();
    }

    @Override
    public String effectiveTradePointId() {
        return TradePointIds.effective(this.tradePointId);
    }

    public String getTradePointDefinitionId() {
        return this.tradePointDefinitionId;
    }

    @Override
    public void bindGeneratedTradePoint(String instanceId, String tradePointDefinitionId) {
        String normalizedInstanceId = TradePointIds.normalize(instanceId);
        if (normalizedInstanceId.isBlank()) {
            return;
        }
        String previousTradePointId = effectiveTradePointId();
        this.instanceId = normalizedInstanceId;
        this.tradePointId = normalizedInstanceId;
        this.tradePointDefinitionId = normalize(tradePointDefinitionId, 256);
        if (this.tradePointDefinitionId.isBlank()) {
            this.tradePointDefinitionId = TradePointIds.DEFAULT;
        }
        if (this.level instanceof ServerLevel serverLevel
            && !previousTradePointId.equals(effectiveTradePointId())) {
            TradePointRegistrationService.unregister(serverLevel,
                previousTradePointId, this.worldPosition);
        }
        registerDefinition();
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ensureIds();
        registerDefinition();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ensureIds();
        registerDefinition();
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("InstanceId", this.instanceId);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("TradePointDefinitionId", this.tradePointDefinitionId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.instanceId = normalize(tag.getString("InstanceId"), 64);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.tradePointDefinitionId = normalize(tag.getString("TradePointDefinitionId"), 256);
        if (this.tradePointId.isBlank()) {
            this.tradePointId = TradePointIds.generated(this.instanceId);
        }
        if (this.tradePointDefinitionId.isBlank()) {
            this.tradePointDefinitionId = TradePointIds.DEFAULT;
        }
        ensureIds();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.trade_point_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TradePointTerminalMenu(containerId, inventory, this.worldPosition,
            this.tradePointId, this.tradePointDefinitionId,
            TradePointSnapshot.empty(this.tradePointDefinitionId, 0, 0.0D), false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void ensureIds() {
        if (this.instanceId == null || this.instanceId.isBlank()) {
            this.instanceId = UUID.randomUUID().toString();
            setChanged();
        }
        if (this.tradePointId == null || this.tradePointId.isBlank()) {
            this.tradePointId = TradePointIds.generated(this.instanceId);
            setChanged();
        }
    }

    private void registerDefinition() {
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointRegistrationService.register(serverLevel, effectiveTradePointId(), this.tradePointDefinitionId, this.worldPosition);
        }
    }

    public void unregisterDefinition() {
        ensureIds();
        if (this.level instanceof ServerLevel serverLevel) {
            TradePointRegistrationService.unregister(serverLevel, effectiveTradePointId(), this.worldPosition);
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
