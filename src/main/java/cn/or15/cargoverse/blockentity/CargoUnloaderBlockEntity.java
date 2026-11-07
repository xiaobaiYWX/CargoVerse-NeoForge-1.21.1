package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.trade.CargoTransactionQuantity;
import cn.or15.cargoverse.trade.TradePointAcquisitionLimit;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;

/** Trade-point-bound physical cargo-unloading instrument controller. */
public final class CargoUnloaderBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private String tradePointId = "";
    private List<String> unloadingPointIds = List.of();
    private long uiRevision;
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

    @Override public String boundTradePointInstanceId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public CargoUnloaderDisplaySnapshot display() { return this.display; }
    public long uiRevision() { return this.uiRevision; }
    public double requestedUnits() { return this.requestedUnits; }
    public String getTradePointId() { return this.tradePointId; }
    public boolean hasTradePointBinding() { return !this.tradePointId.isBlank(); }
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
            () -> CargoUnloaderSurfaces.create(this.worldPosition, facing,
                this.requestedUnits));
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("UnloadingPointIds", unloadingPointBindings());
        tag.putLong("UiRevision", this.uiRevision);
        tag.putDouble("RequestedUnits", this.requestedUnits);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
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
            return CargoUnloaderDisplaySnapshot.EMPTY;
        }
        CargoContainerInstance instance = selectedContainer(level);
        int requested = (int) Math.round(this.requestedUnits);
        if (instance == null) {
            return CargoUnloaderDisplaySnapshot.empty(requested);
        }
        if(cn.or15.cargoverse.trade.LivingCargoService.handles(instance)) return cn.or15.cargoverse.trade.NaturalLivingCargoService.unloaderDisplay(level,null,getTradePointId(),instance,requested);
        if(cn.or15.cargoverse.trade.FluidCargoService.handles(instance)) return cn.or15.cargoverse.trade.FluidCargoService.unloaderDisplay(level,null,getTradePointId(),instance,requested);
        String containerName = instance.displayName();
        if (!instance.hasCargo()) {
            return new CargoUnloaderDisplaySnapshot(instance.containerId(),
                containerName, cn.or15.cargoverse.trade.ItemCargoKey.NONE.id(), "",
                0, instance.container().capacity(), 0.0D, 1.0D, 0, "",
                requested, false);
        }
        var loaded = instance.load();
        var good = CargoDataReloadListener.INSTANCE.get().good(
            ResourceLocation.tryParse(loaded.goodId())).orElse(null);
        String goodName = good == null ? loaded.cargoGood() : good.displayName();
        int capacity = loaded.capacityIn(instance.container());
        double ratio = 1.0D;
        String pointId = TradePointIds.effective(getTradePointId());
        double marketModifier = TradePointPricingService.currentSellModifier(
            level, pointId, loaded.cargoGood());
        double signedModifier = ManufacturerTradeService.signedSellModifier(
            level, pointId, instance.ownerId());
        double modifier = marketModifier * signedModifier;
        var pointState = TradePointDayProcessor.recoveredState(level, pointId);
        var acquisition = pointState.resourceCatalog().acquisition(loaded.cargoGood()).orElse(null);
        boolean demanded = acquisition != null;
        boolean sellable = TradePointRegistrationService.isActive(level, pointId)
            && demanded && good != null
            && instance.isActive() && !instance.isInvalid()
            && !loaded.isInvalid()
            && instance.container().supports(loaded.goodId())
            && ((acquisition == null ? 0 : acquisition.unitPrice()) <= 0
                || (!loaded.currencyId().isBlank()
                    && CurrencyService.isValid(loaded.currencyId())));
        int effectiveUnits = sellable
            ? loaded.content().measure().transferableAmount(requested,loaded.units(),TradePointAcquisitionLimit.remainingNative(pointState,loaded.cargoGood(),loaded.content().measure())) : 0;
        sellable = sellable && TradePointAcquisitionLimit.accepts(pointState,
            loaded.cargoGood(), effectiveUnits,loaded.content().measure());
        int price=0;
        if(sellable) try { price=loaded.content().measure().priceFor(effectiveUnits,acquisition.unitPrice(),marketModifier,signedModifier); }
        catch(ArithmeticException overflow) { sellable=false; }
        return new CargoUnloaderDisplaySnapshot(instance.containerId(),
            containerName, loaded.cargoGood(), goodName, loaded.units(), capacity,
            ratio, modifier, price,
            CurrencyService.displayAbbreviation(loaded.currencyId()),
            requested, sellable).withOperationStep(loaded.content().measure().transferStep());
    }

    public CargoContainerInstance selectedContainer(ServerLevel level) {
        List<CargoLocatorService.ResolvedLocator> points =
            CargoLocatorService.resolveAll(level, CargoLocatorType.UNLOADING,
                this.unloadingPointIds, this.tradePointId);
        return CargoTerminalDetectionService.detect(level, points);
    }
    private void markUpdated() {
        setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
