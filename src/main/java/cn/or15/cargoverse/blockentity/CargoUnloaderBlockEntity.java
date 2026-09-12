package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoSpatialIndex;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.CargoUnloaderTransactionService;
import cn.or15.cargoverse.trade.CargoTransactionQuantity;
import cn.or15.cargoverse.trade.ManufacturerTradeService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointDefinitionResolver;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Trade-point-bound physical cargo-unloading instrument controller. */
public final class CargoUnloaderBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private String tradePointId = "";
    private List<String> unloadingPointIds = List.of();
    private long uiRevision;
    private long selectedContainerId = -1L;
    private double requestedUnits = 1.0D;
    private CargoUnloaderDisplaySnapshot display = CargoUnloaderDisplaySnapshot.EMPTY;

    public CargoUnloaderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CARGO_UNLOADER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  CargoUnloaderBlockEntity unloader) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        unloader.refreshDisplay();
    }

    @Override
    public void bindTradePointInstance(String tradePointId) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
        refreshDisplay();
        markUpdated();
    }

    public void setTerminalConfig(String tradePointId, String locatorBindings) {
        this.tradePointId = TradePointIds.normalize(tradePointId);
        this.unloadingPointIds = CargoLocatorService.parseBindings(locatorBindings,
            CargoLocatorType.UNLOADING);
        this.selectedContainerId = -1L;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
    }

    public CargoUnloaderDisplaySnapshot display() { return this.display; }
    public long uiRevision() { return this.uiRevision; }
    public double requestedUnits() { return this.requestedUnits; }
    public String getTradePointId() { return this.tradePointId; }
    public boolean hasTradePointBinding() { return !this.tradePointId.isBlank(); }
    public List<String> unloadingPointIds() { return this.unloadingPointIds; }
    public String unloadingPointBindings() {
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

    public boolean changeSelectedContainer(int delta) {
        if (!hasTradePointBinding() || delta == 0
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        List<CargoContainerInstance> containers = nearbyContainers(serverLevel);
        if (containers.size() <= 1) return false;
        int current = 0;
        for (int index = 0; index < containers.size(); index++) {
            if (containers.get(index).containerId() == this.selectedContainerId) {
                current = index;
                break;
            }
        }
        this.selectedContainerId = containers.get(Math.floorMod(current
            + Integer.signum(delta), containers.size())).containerId();
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean unloadSelectedCargo(ServerPlayer player) {
        if (!hasTradePointBinding() || player == null
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CargoContainerInstance selected = selectedContainer(serverLevel);
        if (selected == null || selected.containerId() <= 0L) return false;
        CargoUnloaderTransactionService.Result result =
            CargoUnloaderTransactionService.tryUnload(
            player, TradePointIds.effective(getTradePointId()),
            selected.containerId(), (int) Math.round(this.requestedUnits));
        player.displayClientMessage(result.message(), true);
        refreshDisplay();
        return result.success();
    }

    @Override public boolean isWorldUiStructureValid() {
        return this.level != null && CargoUnloaderBlock.isComplete(this.level,
            this.worldPosition, getBlockState());
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(CargoUnloaderBlock.FACING)
            ? state.getValue(CargoUnloaderBlock.FACING) : Direction.NORTH;
        return new WorldUiTargetSnapshot(this.worldPosition,
            CargoUnloaderWorldUi.DEFINITION_ID, this.uiRevision,
            CargoUnloaderSurfaces.create(this.worldPosition, facing,
                this.requestedUnits));
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("UnloadingPointIds", unloadingPointBindings());
        tag.putLong("UiRevision", this.uiRevision);
        tag.putLong("SelectedContainerId", this.selectedContainerId);
        tag.putDouble("RequestedUnits", this.requestedUnits);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.unloadingPointIds = CargoLocatorService.parseBindings(
            tag.getString("UnloadingPointIds"), CargoLocatorType.UNLOADING);
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.selectedContainerId = tag.contains("SelectedContainerId")
            ? tag.getLong("SelectedContainerId") : -1L;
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
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        CargoUnloaderDisplaySnapshot next = scanDisplay(serverLevel);
        if (next.equals(this.display)) return;
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private CargoUnloaderDisplaySnapshot scanDisplay(ServerLevel level) {
        if (!TradePointRegistrationService.isActive(level, getTradePointId())) {
            this.selectedContainerId = -1L;
            return CargoUnloaderDisplaySnapshot.EMPTY;
        }
        CargoContainerInstance instance = selectedContainer(level);
        int requested = (int) Math.round(this.requestedUnits);
        if (instance == null) {
            this.selectedContainerId = -1L;
            return CargoUnloaderDisplaySnapshot.empty(requested);
        }
        this.selectedContainerId = instance.containerId();
        String containerName = instance.container().displayName().isBlank()
            ? instance.containerDefinitionId() : instance.container().displayName();
        if (!instance.hasCargo()) {
            return new CargoUnloaderDisplaySnapshot(instance.containerId(),
                containerName, cn.or15.cargoverse.trade.CargoGood.NONE.id(), "",
                0, instance.container().capacity(), 0.0D, 1.0D, 0, "",
                requested, false);
        }
        var loaded = instance.load();
        var good = CargoDataReloadListener.INSTANCE.get().good(
            ResourceLocation.tryParse(loaded.goodId())).orElse(null);
        String goodName = good == null ? loaded.cargoGood() : good.displayName();
        int capacity = instance.container().capacityFor(loaded.goodId());
        double ratio = loaded.maxIntegrity() <= 0.0D ? 1.0D : loaded.integrityRatio();
        String pointId = TradePointIds.effective(getTradePointId());
        double marketModifier = TradePointPricingService.currentSellModifier(
            level, pointId, loaded.cargoGood());
        double signedModifier = ManufacturerTradeService.signedSellModifier(
            level, pointId, instance.ownerId());
        double modifier = marketModifier * signedModifier;
        var pointState = TradePointDayProcessor.recoveredState(level, pointId);
        var acquisition = pointState.resourceCatalog().acquisition(loaded.cargoGood()).orElse(null);
        boolean demanded = acquisition != null;
        double remaining = !demanded ? 0.0D
            : !acquisition.createInventory() || acquisition.acceptWhenFull()
                ? Double.MAX_VALUE
                : Math.max(0.0D, acquisition.capacityPerGood()
                    - TradePointInventoryService.inputUnits(level, pointId, loaded.cargoGood()));
        boolean sellable = TradePointRegistrationService.isActive(level, pointId)
            && demanded && remaining > 0.0001D && good != null
            && instance.isActive() && !instance.isInvalid()
            && !loaded.isInvalid()
            && instance.container().supports(loaded.goodId())
            && (loaded.good().baseValuePerUnit() <= 0
                || (!loaded.currencyId().isBlank()
                    && CurrencyService.isValid(loaded.currencyId())));
        int effectiveUnits = CargoTransactionQuantity.unloading(requested,
            loaded.units(), sellable ? remaining : 0.0D);
        int price = sellable ? safeRound(loaded.good().baseValuePerUnit()
            * (double) effectiveUnits * marketModifier * ratio
            * signedModifier) : 0;
        return new CargoUnloaderDisplaySnapshot(instance.containerId(),
            containerName, loaded.cargoGood(), goodName, loaded.units(), capacity,
            ratio, modifier, price,
            CurrencyService.displayAbbreviation(loaded.currencyId()),
            requested, sellable);
    }

    private CargoContainerInstance selectedContainer(ServerLevel level) {
        List<CargoContainerInstance> containers = nearbyContainers(level);
        if (containers.isEmpty()) return null;
        return containers.stream().filter(value -> value.containerId()
            == this.selectedContainerId).findFirst().orElse(containers.getFirst());
    }

    private List<CargoContainerInstance> nearbyContainers(ServerLevel level) {
        List<CargoLocatorService.ResolvedLocator> points =
            CargoLocatorService.resolveAll(level, CargoLocatorType.UNLOADING,
                this.unloadingPointIds, this.tradePointId);
        if (points.isEmpty()) return List.of();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        Map<Long, CargoSpatialIndex.IndexedCargo> found = new LinkedHashMap<>();
        for (CargoLocatorService.ResolvedLocator point : points) {
            var box = point.bounds();
            for (CargoSpatialIndex.IndexedCargo cargo : repository.queryPhysicalBounds(
                box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ)) {
                found.putIfAbsent(cargo.containerId(), cargo);
            }
        }
        return found.values().stream()
            .sorted(Comparator.comparingDouble(
                (CargoSpatialIndex.IndexedCargo value) -> points.stream()
                    .mapToDouble(point -> distance(value, point.center())).min()
                    .orElse(Double.MAX_VALUE))
                .thenComparingLong(CargoSpatialIndex.IndexedCargo::containerId))
            .map(value -> repository.findById(value.containerId()))
            .filter(java.util.Objects::nonNull).toList();
    }

    private static double distance(CargoSpatialIndex.IndexedCargo value,
                                   Vec3 center) {
        double x = value.x() - center.x, y = value.y() - center.y,
            z = value.z() - center.z;
        return x * x + y * y + z * z;
    }
    private static int safeRound(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) Math.round(value);
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
