package cn.or15.cargoverse.blockentity;

import net.minecraft.network.chat.Component;
import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import java.util.UUID;
import java.util.List;
import cn.or15.cargoverse.playertrade.PlayerCargoArea;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.menu.PlayerCargoSalesMenu;
import cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu;
import cn.or15.cargoverse.trade.PlayerCargoSalesCatalogue;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.trade.visual.CargoDroneVisuals;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Player-operated cargo terminal and its server-authoritative surface UI. */
public final class PlayerCargoTerminalBlockEntity
    extends PlayerCargoTerminalSurfaceController
    implements cn.or15.cargoverse.playertrade.PlayerTradeOperationController {
    private final cn.or15.cargoverse.playertrade.PlayerTradeInventory inventory = new cn.or15.cargoverse.playertrade.PlayerTradeInventory(this);
    public cn.or15.cargoverse.playertrade.PlayerTradeInventory inventory() {return inventory;}
    private static final int REFRESH_INTERVAL = 10;
    private final CargoTerminalDetectionService.Selection selection = new CargoTerminalDetectionService.Selection();
    private PlayerCargoArea.Alignment areaAlignment = PlayerCargoArea.Alignment.CENTER;
    private boolean areaVisible = true;
    private String selectedSaleKey = "";
    private CargoStructurePreviewSnapshot preview = CargoStructurePreviewSnapshot.EMPTY;
    private double unloadingMass;
    public double unloadingMass() { return unloadingMass; }
    private CargoDroneFlight transferFlight = CargoDroneFlight.IDLE;
    private UUID tradePointId;
    private UUID ownerId;
    private UUID placedBy;
    private long uiRevision;
    private double requestedUnits = 1.0D;
    private ContainerLoaderDisplaySnapshot loaderDisplay =
        ContainerLoaderDisplaySnapshot.EMPTY;
    private CargoUnloaderDisplaySnapshot unloaderDisplay =
        CargoUnloaderDisplaySnapshot.EMPTY;

    public PlayerCargoTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_CARGO_TERMINAL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  PlayerCargoTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        if (!PlayerTradeFacilityAccess.isStatic(level, pos)) return;
        terminal.refreshDisplay();
    }

    public PlayerCargoTerminalType terminalType() {
        return getBlockState().getBlock() instanceof PlayerCargoTerminalBlock block
            ? block.terminalType() : PlayerCargoTerminalType.LOADER;
    }
    @Override public CargoLocatorType locatorType() {
        return terminalType().locatorType();
    }
    @Override public PlayerTradePointComponentType componentType() {
        return terminalType().componentType();
    }

    public boolean isAreaUsable() {
        return !isRemoved() && isWorldUiStructureValid() && PlayerTradeFacilityAccess.isStatic(level, worldPosition);
    }
    @Override public AABB areaBounds() {
        return PlayerCargoArea.bounds(worldPosition, getBlockState().getValue(PlayerCargoTerminalBlock.FACING), areaAlignment);
    }

    public PlayerCargoTerminalBlockEntity operationArea() {
        return isAreaUsable() && core() != null ? this : null;
    }

    @Override public UUID tradePointId() { return tradePointId; }
    @Override public UUID placedBy() { return placedBy; }

    @Override public void recordPlacement(UUID playerId) {
        if (placedBy == null) {
            placedBy = playerId;
            setChanged();
        }
    }

    @Override public UUID ownerId() { return ownerId; }
    public boolean hasTradePointBinding() { return tradePointId != null; }
    public long uiRevision() { return uiRevision; }
    public double requestedUnits() { return requestedUnits; }
    public ContainerLoaderDisplaySnapshot loaderDisplay() { return loaderDisplay; }
    public CargoUnloaderDisplaySnapshot unloaderDisplay() { return unloaderDisplay; }

    public PlayerTradePointBlockEntity core() {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return null;
        PlayerTradePointBlockEntity core = level instanceof ServerLevel serverLevel
            ? PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel,
                tradePointId) : null;
        return core != null && core.isBoundComponent(componentType(),
            worldPosition) ? core : null;
    }

    public boolean bindTo(PlayerTradePointBlockEntity core) {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            || core == null || !core.isAvailable()) return false;
        if (tradePointId != null
            || !core.bindComponent(componentType(), worldPosition)) return false;
        tradePointId = core.tradePointId();
        ownerId = core.ownerId();
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public void unbind() {
        PlayerTradePointBlockEntity bound = core();
        if (bound != null) bound.unbindComponent(componentType(), worldPosition);
        clearBinding();
    }

    public void clearBindingFromCore(UUID coreId) {
        if (coreId != null && coreId.equals(tradePointId)) clearBinding();
    }

    private void clearBinding() {
        selection.clear();
        tradePointId = null;
        ownerId = null;
        loaderDisplay = ContainerLoaderDisplaySnapshot.EMPTY;
        preview = CargoStructurePreviewSnapshot.EMPTY;
        unloaderDisplay = CargoUnloaderDisplaySnapshot.EMPTY;
        unloadingMass = 0;
        uiRevision++;
        markUpdated();
    }

    public boolean setRequestedUnits(double value) {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return false;
        double next = terminalType() == PlayerCargoTerminalType.LOADER
            ? PlayerCargoTerminalWorldUi.AMOUNT_SLIDER.quantize(value)
            : PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - requestedUnits) < 1.0E-9D) return true;
        requestedUnits = next;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public List<PlayerCargoSalesCatalogue.Offer> saleOffers() {
        return terminalType() == PlayerCargoTerminalType.LOADER ? PlayerCargoSalesCatalogue.offers(this) : List.of();
    }
    public String selectedSaleKey() { return selectedSaleKey; }
    public CargoStructurePreviewSnapshot preview() { return preview; }
    public CargoDroneFlight transferFlight() { return transferFlight; }
    public void playTransferFlight(CargoDroneFlight flight) {
        if (!(level instanceof ServerLevel) || transferFlight.playing(level.getGameTime(),2)) return;
        transferFlight = flight;
        markUpdated();
    }
    public boolean areaVisible() { return areaVisible; }

    public boolean toggleAreaVisibility() {
        if (!(level instanceof ServerLevel) || !isAreaUsable()) return false;
        areaVisible = !areaVisible;
        markUpdated();
        return true;
    }

    public PlayerCargoArea.Alignment areaAlignment() { return areaAlignment; }
    public boolean setAreaAlignment(ServerPlayer player, PlayerCargoArea.Alignment alignment) {
        if (alignment == null || !isWorldUiStructureValid() || !cn.or15.cargoverse.playertrade.PlayerTradeStationBinding.canAccessManagement(player,this)) return false;
        if (areaAlignment == alignment) return true;
        areaAlignment = alignment;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }
    public boolean selectCargo(String key) {
        var offers = saleOffers();
        if (offers.stream().noneMatch(offer -> offer.key().equals(key))) return false;
        selectedSaleKey = key;
        refreshDisplay();
        markUpdated();
        return true;
    }
    public boolean changeSelectedCargo(int delta) {
        var offers = saleOffers();
        if (delta == 0 || offers.size() <= 1) return false;
        int index = 0;
        for (int i = 0; i < offers.size(); i++) if (offers.get(i).key().equals(selectedSaleKey)) index = i;
        return selectCargo(offers.get(Math.floorMod(index + Integer.signum(delta), offers.size())).key());
    }
    public boolean openSalesMenu(ServerPlayer player) {
        if (player == null || player.isSpectator() || !player.isAlive() || player.level() != level
            || player.distanceToSqr(worldPosition.getCenter()) > 64 || !isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition) || core() == null) return false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
            (id, inventory, viewer) -> new PlayerCargoSalesMenu(id, inventory, this),
            net.minecraft.network.chat.Component.translatable("screen.cargoverse.player_cargo_sales.title")), worldPosition);
        if (player.containerMenu instanceof PlayerCargoSalesMenu menu) menu.broadcastChanges();
        return true;
    }

    public boolean openAcquisitionMenu(ServerPlayer player) {
        if (terminalType() != PlayerCargoTerminalType.UNLOADER || player == null || player.isSpectator()
            || !player.isAlive() || player.level() != level || player.distanceToSqr(worldPosition.getCenter()) > 64
            || !isWorldUiStructureValid() || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition) || core() == null) return false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
            (id,inventory,viewer) -> new PlayerCargoAcquisitionMenu(id,inventory,this),
            net.minecraft.network.chat.Component.translatable("screen.cargoverse.player_cargo_acquisition.title")),worldPosition);
        if (player.containerMenu instanceof PlayerCargoAcquisitionMenu menu) menu.broadcastChanges();
        return true;
    }

    public boolean scanContainer() {
        if (!(level instanceof ServerLevel server) || operationArea() == null) return false;
        selection.scan(server, areaBounds());
        refreshDisplay();
        return true;
    }

    public CargoContainerInstance selectedContainer(ServerLevel server) {
        return selection.current(server, center -> operationArea() != null
            && CargoTerminalDetectionService.contains(areaBounds(), center));
    }

    public boolean executeTransaction(ServerPlayer player) {
        if (!PlayerTradeFacilityAccess.requireStatic(player,worldPosition) || !isAreaUsable()) return false;
        refreshDisplay();
        return terminalType() == PlayerCargoTerminalType.LOADER
            ? cn.or15.cargoverse.trade.CargoTransferOrderService.openLoading(player,this)
            : cn.or15.cargoverse.trade.CargoTransferOrderService.openUnloading(player,this);
    }

    public void refreshTransferDisplay() { refreshDisplay(); }

    public String selectedGoodId() {
        return loaderDisplay.hasCargo() ? loaderDisplay.cargoGood() : "";
    }

    @Override public void onLoad() {
        super.onLoad();
        CargoDroneVisuals.syncClientFlight(this);
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        if (tradePointId != null
            && !PlayerTradePointSavedData.get(serverLevel).contains(tradePointId)) {
            // The core was removed while this terminal's chunk was unloaded.
            clearBinding();
            return;
        }
        if (tradePointId != null && ownerId == null) {
            ownerId = PlayerTradePointSavedData.get(serverLevel).ownerOf(
                tradePointId);
        }
        refreshDisplay();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("LocalInventory",inventory.save());
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (placedBy != null) tag.putUUID("PlacedBy", placedBy);
        tag.putLong("UiRevision", uiRevision);
        tag.putString("SelectedSaleKey", selectedSaleKey);
        tag.putString("LoadingAlignment", areaAlignment.name());
        tag.putBoolean("AreaVisible", areaVisible);
        tag.putDouble("RequestedUnits", requestedUnits);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.load(tag.getCompound("LocalInventory"),registries);
        tradePointId = tag.hasUUID("TradePointId") ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        placedBy = tag.hasUUID("PlacedBy") ? tag.getUUID("PlacedBy") : null;
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        selectedSaleKey = tag.getString("SelectedSaleKey");
        areaAlignment = PlayerCargoArea.Alignment.read(tag.getString("LoadingAlignment"));
        areaVisible = !tag.contains("AreaVisible", Tag.TAG_BYTE) || tag.getBoolean("AreaVisible");
        preview = CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("ContainerPreview"));
        transferFlight = CargoDroneFlight.read(tag.getCompound("TransferFlight"));
        CargoDroneVisuals.syncClientFlight(this);
        double mass = tag.getDouble("UnloadingMass");
        unloadingMass = Double.isFinite(mass) ? Math.max(0,mass) : 0;
        if (tag.contains("RequestedUnits")) {
            requestedUnits = (terminalType() == PlayerCargoTerminalType.LOADER
                ? PlayerCargoTerminalWorldUi.AMOUNT_SLIDER : PlayerCargoTerminalWorldUi.UNLOAD_AMOUNT_SLIDER)
                .quantize(tag.getDouble("RequestedUnits"));
        }
        if (tag.contains("LoaderDisplay", Tag.TAG_COMPOUND)) {
            loaderDisplay = ContainerLoaderDisplaySnapshot.read(
                tag.getCompound("LoaderDisplay"));
        }
        if (tag.contains("UnloaderDisplay", Tag.TAG_COMPOUND)) {
            unloaderDisplay = CargoUnloaderDisplaySnapshot.read(
                tag.getCompound("UnloaderDisplay"));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.remove("LocalInventory");
        tag.put("LoaderDisplay", loaderDisplay.write());
        tag.put("ContainerPreview", preview.saveToTag());
        tag.put("TransferFlight", transferFlight.write());
        tag.put("UnloaderDisplay", unloaderDisplay.write());
        tag.putDouble("UnloadingMass",unloadingMass);
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void refreshDisplay() {
        if (!(level instanceof ServerLevel serverLevel)
            || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        PlayerTradePointBlockEntity core = core();
        var asset = core == null ? null : selectedContainer(serverLevel);
        if (core == null) selection.clear();
        double previousMass = unloadingMass;
        ContainerLoaderDisplaySnapshot nextLoader = loaderDisplay;
        CargoUnloaderDisplaySnapshot nextUnloader = unloaderDisplay;
        if (terminalType() == PlayerCargoTerminalType.LOADER) {
            nextLoader = buildLoaderDisplay(core, asset);
        } else {
            nextUnloader = buildUnloaderDisplay(core, asset);
        }
        if (nextLoader.equals(loaderDisplay) && nextUnloader.equals(unloaderDisplay) && previousMass == unloadingMass) return;
        if (terminalType() == PlayerCargoTerminalType.LOADER && (nextLoader.containerId() != loaderDisplay.containerId()
            || nextLoader.currentUnits() != loaderDisplay.currentUnits()
            || !nextLoader.loadedCargoGood().equals(loaderDisplay.loadedCargoGood()))) {
            preview = asset == null ? CargoStructurePreviewSnapshot.EMPTY : CargoStructurePreviewSnapshot.read(serverLevel, asset);
        }
        if (terminalType() == PlayerCargoTerminalType.UNLOADER && (nextUnloader.containerId() != unloaderDisplay.containerId()
            || nextUnloader.currentUnits() != unloaderDisplay.currentUnits() || !nextUnloader.cargoGood().equals(unloaderDisplay.cargoGood()))) {
            preview = asset == null ? CargoStructurePreviewSnapshot.EMPTY : CargoStructurePreviewSnapshot.read(serverLevel,asset);
        }
        loaderDisplay = nextLoader;
        unloaderDisplay = nextUnloader;
        uiRevision++;
        markUpdated();
    }

    private ContainerLoaderDisplaySnapshot buildLoaderDisplay(PlayerTradePointBlockEntity core, CargoContainerInstance asset) {
        int requested = (int) Math.round(requestedUnits);
        if (core == null) return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(requested);
        var offers = PlayerCargoSalesCatalogue.offers(this);
        var offer = offers.stream().filter(row -> row.key().equals(selectedSaleKey)).findFirst()
            .orElse(offers.isEmpty() ? null : offers.getFirst());
        selectedSaleKey = offer == null ? "" : offer.key();
        if (offer == null) {
            if (asset == null) return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(requested);
            return new ContainerLoaderDisplaySnapshot(asset.containerId(), asset.displayName(),
                asset.hasCargo() ? asset.load().goodId() : ItemCargoKey.NONE.id(), asset.hasCargo() ? asset.load().units() : 0,
                asset.hasCargo() ? asset.load().capacityIn(asset.container()) : 0, asset.totalMass(), 1,
                ItemCargoKey.NONE.id(), Component.empty(), "", 0, 0, 0, 0, "VB", requested, 0, false);
        }
        int amount = offer.measure().transferableAmount(requested, offer.stock(), Integer.MAX_VALUE);
        int current = asset != null && asset.hasCargo() ? asset.load().units() : 0;
        int capacity = asset == null ? 0 : asset.hasCargo() ? asset.load().capacityIn(asset.container())
            : cn.or15.cargoverse.trade.CargoLoadingRules.equipment(asset).capacityForForm(
                cn.or15.cargoverse.cargo.content.CargoSelectors.kind(offer.key()).form());
        int price;
        try { price = offer.measure().priceFor(amount, offer.price()); }
        catch (ArithmeticException overflow) { price = Integer.MAX_VALUE; }
        return new ContainerLoaderDisplaySnapshot(asset == null ? -1 : asset.containerId(),
            asset == null ? "" : asset.displayName(), asset != null && asset.hasCargo() ? asset.load().goodId() : ItemCargoKey.NONE.id(),
            current, capacity, asset == null ? 0 : asset.totalMass(), 1, offer.key(), offer.name(), "",
            offer.stock(), offer.stock(), offer.unitMass(), price, "VB", requested,
            offer.massFor(amount), false).withOperationStep(offer.operationStep());
    }

    private CargoUnloaderDisplaySnapshot buildUnloaderDisplay(PlayerTradePointBlockEntity core, CargoContainerInstance asset) {
        unloadingMass = 0;
        int requested = (int) Math.round(requestedUnits);
        if (core == null) return CargoUnloaderDisplaySnapshot.empty(requested);
        if (asset == null) return CargoUnloaderDisplaySnapshot.empty(requested);
        if (!asset.hasCargo() || asset.load().content() == null)
            return new CargoUnloaderDisplaySnapshot(asset.containerId(),asset.displayName(),ItemCargoKey.NONE.id(),Component.empty(),0,
                asset.container().capacity(),0,1,0,"VB",requested,false);
        var load = asset.load(); var content = load.content(); var measure = content.measure();
        var listing = inventory.listing(load.goodId());
        int amount = measure.transferableAmount(requested,load.units(),Integer.MAX_VALUE);
        unloadingMass = content.transport().massFor(amount);
        boolean sellable = listing != null && listing.purchasesEnabled() && core.isOperational()
            && asset.isActive() && !asset.isInvalid() && !load.isInvalid();
        int price = 0;
        if (sellable) {
            try { price = measure.priceFor(amount,listing.purchasePrice()); }
            catch (ArithmeticException overflow) { sellable = false; }
        }
        return new CargoUnloaderDisplaySnapshot(asset.containerId(),asset.displayName(),load.goodId(),content.displayName(),
            load.units(),content.capacityIn(asset.container()),0,1,price,"VB",requested,sellable,content.kind(),measure.transferStep());
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
