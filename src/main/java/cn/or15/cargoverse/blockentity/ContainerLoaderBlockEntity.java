package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.CargoLoadingRules;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointInventoryService;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import cn.or15.cargoverse.trade.ManufacturerTradeService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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

/** Trade-point-bound container scanner and packaged instrument controller. */
public final class ContainerLoaderBlockEntity extends BlockEntity
    implements WorldUiController, TradePointInstanceBindingTarget {
    private static final int REFRESH_INTERVAL = 10;
    private String tradePointId = "";
    private List<String> loadingPointIds = List.of();
    private long uiRevision;
    private int selectedCargoIndex;
    private double requestedUnits = 1.0D;
    private ContainerLoaderDisplaySnapshot display =
        ContainerLoaderDisplaySnapshot.EMPTY;

    public ContainerLoaderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONTAINER_LOADER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
                                  ContainerLoaderBlockEntity loader) {
        if (!(level instanceof ServerLevel)
            || (level.getGameTime() + pos.asLong()) % REFRESH_INTERVAL != 0L) return;
        loader.refreshDisplay();
    }

    @Override
    public void bindTradePointInstance(String id) {
        setTradePointId(id);
    }

    @Override public String boundTradePointInstanceId() {
        return tradePointId();
    }

    public String tradePointId() {
        return TradePointIds.normalize(this.tradePointId);
    }

    public boolean hasTradePointBinding() {
        return !tradePointId().isBlank();
    }

    private boolean setTradePointId(String id) {
        String normalized = TradePointIds.normalize(id);
        if (normalized.equals(tradePointId())) return false;
        this.tradePointId = normalized;
        this.selectedCargoIndex = 0;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    private String loadingPointBindings() {
        return CargoLocatorService.serializeBindings(this.loadingPointIds,
            CargoLocatorType.LOADING);
    }

    public ContainerLoaderDisplaySnapshot display() {
        return this.display;
    }

    public long uiRevision() {
        return this.uiRevision;
    }

    public double requestedUnits() {
        return this.requestedUnits;
    }

    public boolean setRequestedUnits(double value) {
        if (!hasTradePointBinding()) return false;
        double next = ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - this.requestedUnits) < 1.0E-9D) return true;
        this.requestedUnits = next;
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedCargo(int delta) {
        if (!hasTradePointBinding() || delta == 0
            || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        CargoContainerInstance container = selectedContainer(serverLevel);
        if(cn.or15.cargoverse.trade.LivingCargoService.handles(container)) {
            int count=cn.or15.cargoverse.trade.NaturalLivingCargoService.select(serverLevel,tradePointId(),container,selectedCargoIndex).count();
            if(count<=1)return false;
            selectedCargoIndex=Math.floorMod(selectedCargoIndex+Integer.signum(delta),count);refreshDisplay();markUpdated();return true;
        }
        if(cn.or15.cargoverse.trade.FluidCargoService.handles(container)) {
            int count=cn.or15.cargoverse.trade.FluidCargoService.select(serverLevel,null,tradePointId(),container,false,selectedCargoIndex,false).count();
            if(count<=1) return false; selectedCargoIndex=Math.floorMod(selectedCargoIndex+Integer.signum(delta),count); refreshDisplay(); markUpdated(); return true;
        }
        List<CargoOption> options = availableOptions(serverLevel, container);
        if (options.size() <= 1) return false;
        this.selectedCargoIndex = Math.floorMod(
            this.selectedCargoIndex + Integer.signum(delta), options.size());
        this.uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean loadSelectedCargo(ServerPlayer player) {
        if (!hasTradePointBinding() || player == null
            || !(this.level instanceof ServerLevel)) {
            return false;
        }
        refreshDisplay();
        return CargoTransferOrderService.openLoading(player, this);
    }

    /** Refreshes the physical display after a confirmed private transfer. */
    public void refreshTransferDisplay() {
        refreshDisplay();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel) refreshDisplay();
    }

    @Override
    public boolean isWorldUiStructureValid() {
        return this.level != null && ContainerLoaderBlock.isComplete(
            this.level, this.worldPosition, getBlockState());
    }

    @Override
    public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(ContainerLoaderBlock.FACING)
            ? state.getValue(ContainerLoaderBlock.FACING) : Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            ContainerLoaderWorldUi.DEFINITION_ID, this.uiRevision, this.requestedUnits,
            () -> ContainerLoaderSurfaces.create(this.worldPosition, facing,
                this.requestedUnits));
    }

    @Override
    protected void saveAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("TradePointId", this.tradePointId);
        tag.putString("LoadingPointIds", loadingPointBindings());
        tag.putLong("UiRevision", this.uiRevision);
        tag.putInt("SelectedCargoIndex", this.selectedCargoIndex);
        tag.putDouble("RequestedUnits", this.requestedUnits);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.loadingPointIds = CargoLocatorService.parseBindings(
            tag.getString("LoadingPointIds"), CargoLocatorType.LOADING);
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.selectedCargoIndex = Math.max(0, tag.getInt("SelectedCargoIndex"));
        if (tag.contains("RequestedUnits")) {
            this.requestedUnits = ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(
                tag.getDouble("RequestedUnits"));
        }
        if (tag.contains("UiDisplay", Tag.TAG_COMPOUND)) {
            this.display = ContainerLoaderDisplaySnapshot.read(
                tag.getCompound("UiDisplay"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiDisplay", this.display.write());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        ContainerLoaderDisplaySnapshot next = scanDisplay(serverLevel);
        if (next.equals(this.display)) return;
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private ContainerLoaderDisplaySnapshot scanDisplay(ServerLevel serverLevel) {
        if (!cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(
            serverLevel, tradePointId())) {
            this.selectedCargoIndex = 0;
            return ContainerLoaderDisplaySnapshot.EMPTY;
        }
        CargoContainerInstance instance = selectedContainer(serverLevel);
        if (instance == null) {
            List<CargoOption> options = availableOptions(serverLevel, null);
            if (options.isEmpty()) this.selectedCargoIndex = 0;
            else this.selectedCargoIndex = Math.floorMod(
                this.selectedCargoIndex, options.size());
            CargoOption selected = options.isEmpty() ? null
                : options.get(this.selectedCargoIndex);
            return withoutContainer(selected,
                (int)Math.round(this.requestedUnits));
        }
        if(cn.or15.cargoverse.trade.LivingCargoService.handles(instance))
            return cn.or15.cargoverse.trade.NaturalLivingCargoService.loaderDisplay(serverLevel,null,tradePointId(),instance,selectedCargoIndex,(int)requestedUnits);
        if(cn.or15.cargoverse.trade.FluidCargoService.handles(instance)) {
            var choice=cn.or15.cargoverse.trade.FluidCargoService.select(serverLevel,null,tradePointId(),instance,false,selectedCargoIndex,false); selectedCargoIndex=choice.index();
            return cn.or15.cargoverse.trade.FluidCargoService.loaderDisplay(serverLevel,null,tradePointId(),instance,selectedCargoIndex,(int)requestedUnits);
        }
        List<CargoOption> options = availableOptions(serverLevel, instance);
        if (options.isEmpty()) this.selectedCargoIndex = 0;
        else this.selectedCargoIndex = Math.min(this.selectedCargoIndex,
            options.size() - 1);
        CargoOption selected = options.isEmpty() ? null
            : options.get(this.selectedCargoIndex);

        int currentUnits = instance.hasCargo() ? instance.load().units() : 0;
        int capacity = selected == null
            ? instance.hasCargo()
                ? instance.load().capacityIn(instance.container())
                : instance.container().capacity()
            : instance.container().capacityFor(selected.cargoGood());
        int requested = (int) Math.round(this.requestedUnits);
        int amount=selected==null?0:selected.measure().transferableAmount(requested,(int)Math.min(Integer.MAX_VALUE,selected.stock()),Math.max(0,capacity-currentUnits));
        boolean capacityExceeded = selected != null && amount==0 && capacity<=currentUnits;
        double cargoFill = instance.hasCargo()
            ? 1.0D : 0.0D;
        double selectedMass = selected == null ? 0.0D
            : selected.measure().massFor(amount,selected.unitMass());
        String containerName = instance.displayName();
        return new ContainerLoaderDisplaySnapshot(
            instance.containerId(), containerName,
            instance.hasCargo() ? instance.load().cargoGood()
                : ItemCargoKey.NONE.id(),
            currentUnits, capacity,
            instance.totalMass(), cargoFill,
            selected == null ? ItemCargoKey.NONE.id() : selected.cargoGood(),
            selected == null ? "" : selected.displayName(),
            selected == null ? "" : selected.affixIdsRaw(),
            selected == null ? 0.0D : selected.stock(),
            selected == null ? 0.0D : selected.maximumStock(),
            selected == null ? 0.0D : selected.unitMass(),
            selected == null ? 0 : selected.totalPriceAmount(amount),
            selected == null ? "" : selected.currencyName(),
            requested, selectedMass, capacityExceeded).withOperationStep(selected==null?1:selected.measure().transferStep());
    }

    public CargoContainerInstance selectedContainer(ServerLevel serverLevel) {
        List<CargoLocatorService.ResolvedLocator> points =
            CargoLocatorService.resolveAll(serverLevel, CargoLocatorType.LOADING,
                this.loadingPointIds, tradePointId());
        return CargoTerminalDetectionService.detect(serverLevel, points);
    }

    private List<CargoOption> availableOptions(ServerLevel level,
                                               CargoContainerInstance container) {
        var listener = CargoDataReloadListener.INSTANCE;
        if (listener.revision() == 0) return List.of();
        var data = listener.get();
        return TradePointDayProcessor.recoveredState(level, tradePointId())
            .resourceCatalog().saleGoods().stream()
            .sorted()
            .filter(id -> TradePointInventoryService.outputUnits(
                level, tradePointId(), id) >= 1.0D)
            .map(ResourceLocation::tryParse)
            .map(data::good)
            .flatMap(java.util.Optional::stream)
            .filter(good -> CargoLoadingRules.acceptsContainer(container, good))
            .map(good -> option(level, container, good))
            .toList();
    }

    private CargoOption option(ServerLevel level,
                               CargoContainerInstance container,
                               ItemCargoOption good) {
        String id = good.id().toString();
        double stock = TradePointInventoryService.outputUnits(level,
            tradePointId(), id);
        var listing = TradePointDayProcessor.recoveredState(level, tradePointId())
            .resourceCatalog().sale(id).orElseThrow();
        double maximumStock = listing.createInventory()
            ? listing.capacityPerGood() : Double.MAX_VALUE;
        double priceModifier = TradePointPricingService.currentBuyModifier(
            level, tradePointId(), id)
            * (container == null ? 1.0D
                : ManufacturerTradeService.signedBuyModifier(level,
                    tradePointId(), container.ownerId()));
        String currencyId = container != null && container.hasCargo()
            && !container.load().settlementCurrencyId().isBlank()
            ? container.load().settlementCurrencyId()
            : good.tradeCurrency().toString();
        String affixes = good.transport().affixIdsRaw();
        return new CargoOption(id, good.displayName(), good.unitMass(),
            affixes, good.measure().availableNative(stock), good.measure().availableNative(maximumStock), listing.unitPrice(),
            TradePointPricingService.currentBuyModifier(level,tradePointId(),id),
            container==null?1:ManufacturerTradeService.signedBuyModifier(level,tradePointId(),container.ownerId()),
            CurrencyService.displayAbbreviation(currencyId),good.measure().transferStep());
    }

    private static ContainerLoaderDisplaySnapshot withoutContainer(
        CargoOption selected, int requested) {
        return new ContainerLoaderDisplaySnapshot(-1L, "",
            ItemCargoKey.NONE.id(), 0, 0, 0.0D, 0.0D,
            selected == null ? ItemCargoKey.NONE.id() : selected.cargoGood(),
            selected == null ? "" : selected.displayName(),
            selected == null ? "" : selected.affixIdsRaw(),
            selected == null ? 0.0D : selected.stock(),
            selected == null ? 0.0D : selected.maximumStock(),
            selected == null ? 0.0D : selected.unitMass(),
            selected == null ? 0 : selected.totalPrice(requested),
            selected == null ? "" : selected.currencyName(), requested,
            selected == null ? 0.0D : selected.unitMass() * requested,
            false).withOperationStep(selected==null?1:selected.measure().transferStep());
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

    private record CargoOption(String cargoGood, String displayName,
                               double unitMass, String affixIdsRaw,
                               double stock, double maximumStock,
                               int baseUnitPrice, double marketModifier, double signedModifier,
                               String currencyName, int stackSize) {
        private cn.or15.cargoverse.cargo.content.CargoMeasure measure() { return cn.or15.cargoverse.cargo.content.CargoMeasure.items(stackSize); }
        private int totalPrice(int groups) { return totalPriceAmount(measure().transferableAmount(groups,(int)stock,Integer.MAX_VALUE)); }
        private int totalPriceAmount(int amount) {
            try { return measure().priceFor(amount,baseUnitPrice,marketModifier,signedModifier); }
            catch(ArithmeticException overflow) { return Integer.MAX_VALUE; }
        }
    }
}
