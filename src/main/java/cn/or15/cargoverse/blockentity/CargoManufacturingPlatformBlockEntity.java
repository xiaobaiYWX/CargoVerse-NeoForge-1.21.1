package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.manufacturing.CargoManufacturingDisplayService;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.ship.CargoContainerSpawnResult;
import cn.or15.cargoverse.ship.CargoContainerSpawner;
import cn.or15.cargoverse.trade.CargoContainerOfferService;
import cn.or15.cargoverse.trade.CargoManufacturingPurchaseService;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Independent controller and synchronized display state for the large platform. */
public final class CargoManufacturingPlatformBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private static final int MAX_SPAWN_OFFSET = 64;
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private int spawnOffsetX;
    private int spawnOffsetY = 1;
    private int spawnOffsetZ;
    private int selectedRecipe;
    private int selectedStockPage;
    private long uiRevision;
    private CargoManufacturingPlatformDisplaySnapshot display =
        CargoManufacturingPlatformDisplaySnapshot.EMPTY;

    public CargoManufacturingPlatformBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_MANUFACTURING_PLATFORM.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoManufacturingPlatformBlockEntity platform) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        platform.refreshDisplay();
    }

    public void setTerminalConfig(String tradePointId, int x, int y, int z) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
        this.spawnOffsetX = clampOffset(x);
        this.spawnOffsetY = clampOffset(y);
        this.spawnOffsetZ = clampOffset(z);
        resetSelection();
        refreshDisplay();
        markUpdated();
    }

    @Override
    public void bindTradePointInstance(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (normalized.isBlank() || normalized.equals(this.tradePointId)) return;
        this.tradePointId = normalized;
        resetSelection();
        refreshDisplay();
        markUpdated();
    }

    public String getTradePointId() { return this.tradePointId; }
    public int getSpawnOffsetX() { return this.spawnOffsetX; }
    public int getSpawnOffsetY() { return this.spawnOffsetY; }
    public int getSpawnOffsetZ() { return this.spawnOffsetZ; }
    public CargoManufacturingPlatformDisplaySnapshot display() { return display; }
    public long uiRevision() { return uiRevision; }
    public boolean isBound() { return !this.tradePointId.isBlank(); }

    public CargoContainerSpawnResult spawnEmptyContainer(
        ServerLevel level, CargoContainerOfferService.Offer offer,
        CargoContainerInstance asset, BlockPos terminalOffset
    ) {
        return CargoContainerSpawner.spawn(level, offer, asset,
            this.worldPosition, terminalOffset);
    }

    public boolean changeRecipe(int delta) {
        if (delta == 0 || !(level instanceof ServerLevel serverLevel)) return false;
        List<CargoManufacturingOfferService.Offer> offers =
            CargoManufacturingOfferService.catalog(serverLevel,
                this.tradePointId).offers();
        if (offers.size() <= 1) return false;
        selectedRecipe = Math.floorMod(selectedRecipe + Integer.signum(delta),
            offers.size());
        selectedStockPage = 0;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeStockPage(int delta) {
        if (delta == 0 || display.stockPageCount() <= 1) return false;
        selectedStockPage = Math.floorMod(
            selectedStockPage + Integer.signum(delta),
            display.stockPageCount());
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean makeSelected(ServerPlayer player) {
        if (player == null || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        List<CargoManufacturingOfferService.Offer> offers =
            CargoManufacturingOfferService.catalog(serverLevel,
                this.tradePointId).offers();
        if (offers.isEmpty()) return false;
        var offer = offers.get(Math.min(selectedRecipe, offers.size() - 1));
        var result = CargoManufacturingPurchaseService.purchase(player, this,
            offer.saleSlotKey());
        player.displayClientMessage(result.message(), true);
        refreshDisplay();
        return result.success();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) refreshDisplay();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return level != null && CargoManufacturingPlatformBlock.isComplete(
            level, worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        return new WorldUiTargetSnapshot(worldPosition,
            CargoManufacturingPlatformWorldUi.DEFINITION_ID, uiRevision,
            CargoManufacturingPlatformSurfaces.create(worldPosition,
                getBlockState().getValue(CargoManufacturingPlatformBlock.FACING)));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Lock", CARRY_ON_LOCK);
        tag.putString("TradePointId", this.tradePointId);
        tag.putInt("SpawnOffsetX", this.spawnOffsetX);
        tag.putInt("SpawnOffsetY", this.spawnOffsetY);
        tag.putInt("SpawnOffsetZ", this.spawnOffsetZ);
        tag.putInt("SelectedRecipe", selectedRecipe);
        tag.putInt("SelectedStockPage", selectedStockPage);
        tag.putLong("UiRevision", uiRevision);
        tag.put("ManufacturingDisplay", display.write());
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.spawnOffsetX = readOffset(tag, "SpawnOffsetX", 0);
        this.spawnOffsetY = readOffset(tag, "SpawnOffsetY", 1);
        this.spawnOffsetZ = readOffset(tag, "SpawnOffsetZ", 0);
        selectedRecipe = Math.max(0, tag.getInt("SelectedRecipe"));
        selectedStockPage = Math.max(0, tag.getInt("SelectedStockPage"));
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        display = tag.contains("ManufacturingDisplay", Tag.TAG_COMPOUND)
            ? CargoManufacturingPlatformDisplaySnapshot.read(
                tag.getCompound("ManufacturingDisplay"))
            : CargoManufacturingPlatformDisplaySnapshot.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private void resetSelection() {
        selectedRecipe = 0;
        selectedStockPage = 0;
    }

    private void refreshDisplay() {
        if (!(level instanceof ServerLevel serverLevel) || !isBound()) {
            updateDisplay(CargoManufacturingPlatformDisplaySnapshot.EMPTY);
            return;
        }
        var catalog = CargoManufacturingOfferService.catalog(serverLevel,
            this.tradePointId);
        List<CargoManufacturingOfferService.Offer> offers = catalog.offers();
        if (offers.isEmpty()) {
            updateDisplay(CargoManufacturingPlatformDisplaySnapshot.EMPTY);
            return;
        }
        selectedRecipe = Math.min(selectedRecipe, offers.size() - 1);
        var projection = CargoManufacturingDisplayService.project(serverLevel,
            offers.get(selectedRecipe), selectedRecipe, offers.size(),
            selectedStockPage, catalog.stock());
        selectedStockPage = projection.stockPage();
        updateDisplay(projection.snapshot());
    }

    private void updateDisplay(CargoManufacturingPlatformDisplaySnapshot next) {
        if (next.equals(display)) return;
        display = next;
        uiRevision++;
        markUpdated();
    }

    private static int readOffset(CompoundTag tag, String key, int fallback) {
        return tag.contains(key) ? clampOffset(tag.getInt(key)) : fallback;
    }

    private static int clampOffset(int value) {
        return Math.max(-MAX_SPAWN_OFFSET,
            Math.min(MAX_SPAWN_OFFSET, value));
    }

    public Component getDisplayName() {
        return Component.translatable(
            "block.cargoverse.cargo_manufacturing_platform");
    }
}
