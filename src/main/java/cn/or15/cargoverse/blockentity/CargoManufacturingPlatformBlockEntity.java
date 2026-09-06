package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.manufacturing.CargoManufacturingDisplayService;
import cn.or15.cargoverse.manufacturing.CargoManufacturingOfferService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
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
    private static final String CARRY_ON_LOCK = "cargoverse:terminal";

    private String tradePointId = "";
    private String spawnPointId = "";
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

    public void setTerminalConfig(String tradePointId, String spawnPointId) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
        this.spawnPointId = CargoLocatorService.parseBindings(spawnPointId,
            CargoLocatorType.SPAWN).stream().findFirst().orElse("");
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
    public String getSpawnPointId() { return this.spawnPointId; }
    public CargoManufacturingPlatformDisplaySnapshot display() { return display; }
    public long uiRevision() { return uiRevision; }
    public boolean isBound() { return !this.tradePointId.isBlank(); }

    public CargoContainerSpawnResult spawnEmptyContainer(
        ServerLevel level, CargoContainerOfferService.Offer offer,
        CargoContainerInstance asset, BlockPos spawnOrigin
    ) {
        return CargoContainerSpawner.spawn(level, offer, asset,
            spawnOrigin, BlockPos.ZERO);
    }

    public java.util.Optional<CargoLocatorService.ResolvedLocator> spawnPoint(
        ServerLevel level) {
        return CargoLocatorService.resolveSpawn(level, this.spawnPointId,
            this.tradePointId);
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
        if (spawnPoint(serverLevel).isEmpty()) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.cargo_manufacturing_platform.missing_spawn_point"),
                true);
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
        tag.putString("SpawnPointId", this.spawnPointId);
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
        this.spawnPointId = CargoLocatorService.parseBindings(
            tag.getString("SpawnPointId"), CargoLocatorType.SPAWN).stream()
            .findFirst().orElse("");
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
        if (!(level instanceof ServerLevel serverLevel) || !isBound()
            || spawnPoint(serverLevel).isEmpty()) {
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

    public Component getDisplayName() {
        return Component.translatable(
            "block.cargoverse.cargo_manufacturing_platform");
    }
}
