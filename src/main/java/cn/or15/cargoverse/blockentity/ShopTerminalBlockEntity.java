package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.menu.ShopTerminalMenu;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.shop.ShopDefinition;
import cn.or15.cargoverse.shop.ShopDefinitionReloadListener;
import cn.or15.cargoverse.trade.CargoShippingLicense;
import cn.or15.cargoverse.trade.CargoShippingLicenseSavedData;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointProgressionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class ShopTerminalBlockEntity extends BlockEntity implements MenuProvider {
    private final ShopTerminalCatalog catalog = new ShopTerminalCatalog();
    private final ShopTerminalOutputInventory outputInventory = new ShopTerminalOutputInventory();
    private final ShopTerminalPricing pricing = new ShopTerminalPricing();

    public ShopTerminalBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SHOP_TERMINAL.get(), pos, blockState);
    }

    public void open(ServerPlayer player) {
        ShopDefinition definition = ShopDefinitionReloadListener.INSTANCE.get(this.catalog.shopDefinitionId());
        syncTradePointDefinitionCache(player.serverLevel());
        ensureVisibleCommodities(definition);
        boolean adminMode = CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
        int licenseExperience = CargoShippingLicenseSavedData.get(player.serverLevel()).getExperience(player.getUUID());
        String licenseLevel = CargoShippingLicense.progress(licenseExperience).currentLevel();
        player.openMenu(this, buf -> ShopTerminalMenu.writeSnapshot(
            buf,
            this.worldPosition,
            this.catalog.shopDefinitionId(),
            effectiveTradePointId(),
            definition,
            currentVisibleCommodityIds(definition),
            adminMode,
            licenseLevel,
            index -> definition == null ? 0 : availablePurchases(index, definition),
            index -> definition == null ? 0 : resolvedPrice(index, definition)
        ));
    }

    public void useOutputSide(ServerPlayer player) {
        if (!this.outputInventory.claim(player)) {
            player.displayClientMessage(Component.translatable("message.cargoverse.shop.output.empty"), true);
            return;
        }
        markUpdated();
        player.displayClientMessage(Component.translatable("message.cargoverse.shop.output.claimed"), true);
    }

    public String getShopDefinitionId() {
        return this.catalog.shopDefinitionId();
    }

    public void setShopDefinitionId(String shopDefinitionId) {
        this.catalog.setShopDefinitionId(shopDefinitionId);
        markUpdated();
    }

    public String getTradePointId() {
        return this.catalog.tradePointId();
    }

    public String effectiveTradePointId() {
        return this.catalog.tradePointId();
    }

    public boolean isTradePointBound() {
        return hasBoundTradePoint();
    }

    public void bindGeneratedTradePoint(String tradePointId, String tradePointDefinitionId) {
        if (this.catalog.bindGenerated(tradePointId, tradePointDefinitionId, this.worldPosition)) setChanged();
    }

    public void setConfig(String tradePointId) {
        this.catalog.setTradePointId(tradePointId);
        syncTradePointDefinitionCache();
        this.catalog.selectShopDefinition(this.worldPosition);
        this.catalog.clearVisible();
        markUpdated();
    }

    public String pointKey() {
        return this.worldPosition.getX() + "," + this.worldPosition.getY() + "," + this.worldPosition.getZ();
    }

    public int availablePurchases(int commodityIndex, ShopDefinition definition) {
        if (!(this.level instanceof ServerLevel serverLevel)) return 0;
        return this.pricing.availablePurchases(serverLevel, effectiveTradePointId(), this.catalog,
            commodityIndex, definition, hasBoundTradePoint());
    }

    public boolean hasPendingOutput() {
        return this.outputInventory.hasOutput();
    }

    public void setPendingOutput(List<ItemStack> stacks) {
        this.outputInventory.replace(stacks);
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            syncOutputState();
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        syncTradePointDefinitionCache();
        ShopTerminalPersistence.save(tag, registries, new ShopTerminalPersistence.State(
            this.catalog.shopDefinitionId(), this.catalog.tradePointId(), this.catalog.cachedTradePointDefinitionId(),
            this.catalog.appliedListCapacity(), this.catalog.visibleCommodityIds(), this.outputInventory.snapshot()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ShopTerminalPersistence.State state = ShopTerminalPersistence.load(tag, registries);
        this.catalog.load(state);
        this.outputInventory.replace(state.pendingOutput());
        syncOutputState();
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        syncOutputState();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.cargoverse.shop_terminal");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShopTerminalMenu(containerId, inventory, this.worldPosition, this.catalog.shopDefinitionId(), effectiveTradePointId(), java.util.List.of(), false, "S");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void ensureVisibleCommodities(ShopDefinition definition) {
        if (this.catalog.synchronize(definition, hasBoundTradePoint(), currentProsperity(),
            resolvedBaseListCount(), this.worldPosition)) setChanged();
    }

    public List<String> currentVisibleCommodityIds(ShopDefinition definition) {
        ensureVisibleCommodities(definition);
        return this.catalog.visibleCommodityIds();
    }

    public int resolvedPrice(int commodityIndex, ShopDefinition definition) {
        ServerLevel serverLevel = this.level instanceof ServerLevel value ? value : null;
        if (serverLevel != null) syncTradePointDefinitionCache(serverLevel);
        return this.pricing.resolvedPrice(serverLevel, effectiveTradePointId(), commodityIndex, definition);
    }

    public boolean isProsperityUnlocked(ShopDefinition.Commodity commodity) {
        return ShopTerminalPricing.isProsperityUnlocked(commodity, currentProsperity());
    }

    private double currentProsperity() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return 0.0D;
        }
        if (!hasBoundTradePoint()) {
            return 0.0D;
        }
        syncTradePointDefinitionCache(serverLevel);
        return TradePointProgressionService.currentProsperity(serverLevel, effectiveTradePointId());
    }

    private boolean hasBoundTradePoint() {
        if (this.catalog.tradePointId().isBlank() || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return TradePointRegistrationService.isActive(serverLevel, effectiveTradePointId());
    }

    private int resolvedBaseListCount() {
        if (!(this.level instanceof ServerLevel serverLevel) || !hasBoundTradePoint()) {
            return 0;
        }
        syncTradePointDefinitionCache(serverLevel);
        return Math.max(0, TradePointProgressionService.initialListCount(serverLevel, effectiveTradePointId()));
    }

    private void syncTradePointDefinitionCache() {
        if (this.level instanceof ServerLevel serverLevel) {
            syncTradePointDefinitionCache(serverLevel);
        }
    }

    private void syncTradePointDefinitionCache(ServerLevel serverLevel) {
        if (this.catalog.tradePointId().isBlank()) return;
        String resolved = TradePointRegistrationService.registeredDefinitionId(serverLevel, effectiveTradePointId());
        if (this.catalog.updateCachedTradePointDefinition(resolved)) setChanged();
    }

    private void syncOutputState() {
        this.outputInventory.synchronizeBlockState(this.level, this.worldPosition);
    }
}
