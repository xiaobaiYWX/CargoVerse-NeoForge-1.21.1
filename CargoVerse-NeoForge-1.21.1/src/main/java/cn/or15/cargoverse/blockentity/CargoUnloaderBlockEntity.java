package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.menu.NaturalCargoAcquisitionMenu;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.TradePointAcquisitionLimit;
import cn.or15.cargoverse.trade.ManufacturerTradeService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.trade.visual.CargoDroneVisuals;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;

/** Trade-point-bound physical cargo-unloading instrument controller. */
public final class CargoUnloaderBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private final CargoTerminalDetectionService.Selection selection = new CargoTerminalDetectionService.Selection();
    private CargoDroneFlight transferFlight = CargoDroneFlight.IDLE;
    private CargoStructurePreviewSnapshot preview = CargoStructurePreviewSnapshot.EMPTY;
    private double requestedMass;
    private int supplyRemaining;

    public boolean isSupply() { return getBlockState().getBlock() instanceof CargoUnloaderBlock terminal && terminal.isSupply(); }
    public int supplyRemaining() { return supplyRemaining; }
    private String tradePointId = "";
    private String boxManufacturer = "";
    public String boxManufacturer() { return boxManufacturer; }
    private List<String> unloadingPointIds = List.of();
    private long uiRevision;
    private double requestedUnits = 1.0D;
    private CargoUnloaderDisplaySnapshot display = CargoUnloaderDisplaySnapshot.EMPTY;

    public CargoUnloaderBlockEntity(BlockPos pos, BlockState state) {
        super(state.getBlock() instanceof CargoUnloaderBlock terminal && terminal.isSupply()
            ? ModBlockEntities.MATERIAL_SUPPLY_TERMINAL.get() : ModBlockEntities.CARGO_UNLOADER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoUnloaderBlockEntity unloader) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        unloader.refreshDisplay();
    }

    @Override
    public void bindTradePointInstance(String tradePointId) {
        String normalized = TradePointIds.normalize(tradePointId);
        if (!normalized.equals(this.tradePointId)) selection.clear();
        this.tradePointId = normalized;
        refreshDisplay();
        markUpdated();
    }

    @Override public String boundTradePointInstanceId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public CargoUnloaderDisplaySnapshot display() { return this.display; }
    public CargoDroneFlight transferFlight() { return this.transferFlight; }
    public CargoStructurePreviewSnapshot preview() { return this.preview; }
    public double requestedMass() { return this.requestedMass; }
    public long uiRevision() { return this.uiRevision; }
    public double requestedUnits() { return this.requestedUnits; }
    public String getTradePointId() { return this.tradePointId; }
    public boolean hasTradePointBinding() { return !this.tradePointId.isBlank(); }

    public void playTransferFlight(CargoDroneFlight flight) {
        if (!(this.level instanceof ServerLevel)
            || this.transferFlight.playing(this.level.getGameTime(), isSupply() ? 2 : 1)) return;
        this.transferFlight = flight;
        markUpdated();
    }

    private String unloadingPointBindings() {
        return CargoLocatorService.serializeBindings(this.unloadingPointIds,
            CargoLocatorType.UNLOADING);
    }

    public boolean setRequestedUnits(double value) {
        if (!hasTradePointBinding()) return false;
        double next = CargoUnloaderWorldUi.AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - this.requestedUnits) < 1.0E-9D) return true;
        this.requestedUnits = next;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean openAcquisitionMenu(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || !hasTradePointBinding()
            || !isWorldUiStructureValid() || player.level() != level
            || player.distanceToSqr(worldPosition.getCenter()) > 64
            || !TradePointRegistrationService.isActive(player.serverLevel(), getTradePointId())) return false;
        if (isSupply()) {
            cn.or15.cargoverse.network.SupplyCatalogPacket.open(player, getTradePointId());
            return true;
        }
        player.openMenu(new SimpleMenuProvider(
            (id, inventory, viewer) -> new NaturalCargoAcquisitionMenu(id, inventory, this),
            Component.translatable("screen.cargoverse.cargo_acquisition.title")), worldPosition);
        if (player.containerMenu instanceof NaturalCargoAcquisitionMenu menu) menu.broadcastChanges();
        return true;
    }

    public boolean unloadSelectedCargo(ServerPlayer player) {
        if (!hasTradePointBinding() || player == null
            || !(this.level instanceof ServerLevel)) {
            return false;
        }
        refreshDisplay();
        return CargoTransferOrderService.openUnloading(player, this);
    }

    /** Refreshes the physical display after a confirmed private transfer. */
    public void refreshTransferDisplay() {
        refreshDisplay();
    }

    @Override public boolean isWorldUiStructureValid() {
        return this.level != null && CargoUnloaderBlock.isComplete(this.level,
            this.worldPosition, getBlockState());
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(CargoUnloaderBlock.FACING)
            ? state.getValue(CargoUnloaderBlock.FACING) : Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            CargoUnloaderWorldUi.DEFINITION_ID, this.uiRevision, this.requestedUnits,
            () -> isSupply() ? CargoUnloaderSurfaces.createSupply(this.worldPosition, facing, this.requestedUnits)
                : CargoUnloaderSurfaces.create(this.worldPosition, facing, this.requestedUnits));
    }

    @Override public void onLoad() {
        super.onLoad();
        TradePointTerminalBindingService.trackLoaded(this);
        CargoDroneVisuals.syncClientFlight(this);
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("BoxManufacturer", boxManufacturer);
        tag.putString("UnloadingPointIds", unloadingPointBindings());
        tag.putLong("UiRevision", this.uiRevision);
        tag.putDouble("RequestedUnits", this.requestedUnits);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.preview = CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("ContainerPreview"));
        this.supplyRemaining = tag.getInt("SupplyRemaining");
        double mass = tag.getDouble("RequestedMass");
        this.requestedMass = Double.isFinite(mass) ? Math.max(0, mass) : 0;
        this.transferFlight = CargoDroneFlight.read(tag.getCompound("TransferFlight"));
        CargoDroneVisuals.syncClientFlight(this);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.boxManufacturer = tag.getString("BoxManufacturer");
        this.unloadingPointIds = CargoLocatorService.parseBindings(
            tag.getString("UnloadingPointIds"), CargoLocatorType.UNLOADING);
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        if (tag.contains("RequestedUnits")) {
            this.requestedUnits = CargoUnloaderWorldUi.AMOUNT_SLIDER.quantize(
                tag.getDouble("RequestedUnits"));
        }
        if (tag.contains("UiDisplay", Tag.TAG_COMPOUND)) {
            this.display = CargoUnloaderDisplaySnapshot.read(tag.getCompound("UiDisplay"));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiDisplay", this.display.write());
        tag.put("ContainerPreview", this.preview.saveToTag());
        tag.putDouble("RequestedMass", this.requestedMass);
        if (isSupply()) tag.putInt("SupplyRemaining", supplyRemaining);
        tag.put("TransferFlight", this.transferFlight.write());
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        double previousMass = requestedMass;
        int previousRemaining = supplyRemaining;
        String manufacturer = cn.or15.cargoverse.trade.TradePointDefinitionResolver.resolveBound(serverLevel, tradePointId)
            .map(cn.or15.cargoverse.trade.TradePointDefinition::manufacturer).map(Object::toString).orElse("");
        boolean brandChanged = !manufacturer.equals(boxManufacturer);
        boxManufacturer = manufacturer;
        CargoUnloaderDisplaySnapshot next = scanDisplay(serverLevel);
        if (next.equals(display) && previousMass == requestedMass && previousRemaining == supplyRemaining && !brandChanged) return;
        if (next.containerId() != display.containerId() || next.currentUnits() != display.currentUnits()
            || !next.cargoGood().equals(display.cargoGood())) {
            var asset = next.hasContainer()
                ? CargoInstanceRepository.get(serverLevel).peekById(next.containerId()) : null;
            preview = asset == null ? CargoStructurePreviewSnapshot.EMPTY
                : CargoStructurePreviewSnapshot.read(serverLevel, asset);
        }
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private CargoUnloaderDisplaySnapshot scanDisplay(ServerLevel level) {
        requestedMass = 0;
        supplyRemaining = 0;
        int requested = (int) Math.round(requestedUnits);
        if (!TradePointRegistrationService.isActive(level, getTradePointId())) {
            selection.clear();
            return CargoUnloaderDisplaySnapshot.empty(requested);
        }
        var asset = selectedContainer(level);
        if (asset == null) return CargoUnloaderDisplaySnapshot.empty(requested);
        var load = asset.load();
        if (!asset.hasCargo() || load.content() == null) {
            return new CargoUnloaderDisplaySnapshot(asset.containerId(), asset.displayName(),
                ItemCargoKey.NONE.id(), Component.empty(), 0, asset.container().capacity(), 0, 1, 0, "", requested, false);
        }
        var content = load.content();
        var measure = content.measure();
        String key = load.goodId();
        if (isSupply()) {
            supplyRemaining = cn.or15.cargoverse.trade.TradePointSupplyService.remaining(level, getTradePointId(), key);
            int amount = measure.transferableAmount(requested, load.units(), supplyRemaining);
            requestedMass = content.transport().massFor(amount);
            return new CargoUnloaderDisplaySnapshot(asset.containerId(), asset.displayName(), key, content.displayName(),
                load.units(), content.capacityIn(asset.container()), 0, 1, 0, "", requested, amount > 0,
                content.kind(), measure.transferStep());
        }
        var point = TradePointDayProcessor.recoveredState(level, getTradePointId());
        var acquisition = point.acquisition(key).orElse(null);
        int available = acquisition == null ? Integer.MAX_VALUE
            : TradePointAcquisitionLimit.remainingNative(point, acquisition, measure);
        int amount = measure.transferableAmount(requested, load.units(), available);
        requestedMass = content.transport().massFor(amount);
        double market = TradePointPricingService.currentSellModifier(level, getTradePointId(), key);
        double signed = ManufacturerTradeService.signedSellModifier(level, getTradePointId(), asset.ownerId());
        boolean sellable = acquisition != null && amount > 0 && asset.isActive()
            && !asset.isInvalid() && !load.isInvalid();
        int price = 0;
        if (sellable) {
            try {
                price = measure.priceFor(amount, acquisition.unitPrice(), market, signed);
            } catch (ArithmeticException overflow) {
                sellable = false;
            }
        }
        return new CargoUnloaderDisplaySnapshot(asset.containerId(), asset.displayName(), key, content.displayName(),
            load.units(), content.capacityIn(asset.container()), 0, market * signed, price,
            CurrencyService.displayAbbreviation(load.currencyId()), requested, sellable, content.kind(), measure.transferStep());
    }

    public boolean scanContainer() {
        if (!(level instanceof ServerLevel server) || !isWorldUiStructureValid()
            || !TradePointRegistrationService.isActive(server, getTradePointId())) return false;
        selection.scan(server, operationPoints(server));
        refreshDisplay();
        return true;
    }

    public CargoContainerInstance selectedContainer(ServerLevel server) {
        return selection.current(server, center -> isWorldUiStructureValid()
            && TradePointRegistrationService.isActive(server, getTradePointId())
            && operationPoints(server).stream().anyMatch(point -> CargoTerminalDetectionService.contains(point.bounds(), center)));
    }

    private List<CargoLocatorService.ResolvedLocator> operationPoints(ServerLevel server) {
        return CargoLocatorService.resolveAll(server, CargoLocatorType.UNLOADING, unloadingPointIds, getTradePointId());
    }
    private void markUpdated() {
        setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
