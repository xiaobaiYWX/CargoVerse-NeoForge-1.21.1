package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import cn.or15.cargoverse.trade.visual.CargoDroneVisuals;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.trade.TradePointRegistrationService;
import cn.or15.cargoverse.trade.TradePointDayProcessor;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.trade.TradePointPricingService;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import cn.or15.cargoverse.trade.ManufacturerTradeService;
import cn.or15.cargoverse.trade.TradePointInstanceBindingTarget;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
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
    private final CargoTerminalDetectionService.Selection selection = new CargoTerminalDetectionService.Selection();
    private CargoDroneFlight transferFlight = CargoDroneFlight.IDLE;
    public CargoDroneFlight transferFlight() { return transferFlight; }
    public void playTransferFlight(CargoDroneFlight flight) {
        if (!(this.level instanceof ServerLevel) || this.transferFlight.playing(this.level.getGameTime(),1)) return;
        this.transferFlight = flight;
        markUpdated();
    }

    private CargoStructurePreviewSnapshot preview = CargoStructurePreviewSnapshot.EMPTY;
    public CargoStructurePreviewSnapshot preview() { return preview; }
    private String tradePointId = "";
    private String boxManufacturer = "";
    public String boxManufacturer() { return boxManufacturer; }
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
        selection.clear();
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
        if(!hasTradePointBinding() || delta==0 || !(level instanceof ServerLevel server))return false;
        var keys=selectableCargoKeys(server);if(keys.size()<=1)return false;
        selectedCargoIndex=Math.floorMod(selectedCargoIndex+Integer.signum(delta),keys.size());
        uiRevision++;refreshDisplay();markUpdated();return true;
    }

    /** Surface controls select unlocked offers independently of the loading area and current container. */
    public List<String> selectableCargoKeys(ServerLevel level) {
        return TradePointDayProcessor.recoveredState(level,tradePointId()).saleGoods().stream().sorted().toList();
    }
    public String selectedCargoKey(ServerLevel level) {
        var keys=selectableCargoKeys(level);
        return keys.isEmpty()?ItemCargoKey.NONE.id():keys.get(Math.floorMod(selectedCargoIndex,keys.size()));
    }

    public boolean selectCargo(String key) {
        if (!(level instanceof ServerLevel server) || !hasTradePointBinding()) return false;
        int index=selectableCargoKeys(server).indexOf(key);
        if(index<0)return false;
        selectedCargoIndex=index;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean openSalesMenu(ServerPlayer player) {
        if(player.isSpectator() || !hasTradePointBinding() || !isWorldUiStructureValid()
            || player.level()!=level || player.distanceToSqr(worldPosition.getCenter())>64
            || !cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(player.serverLevel(),tradePointId()))return false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
            (id,inventory,viewer)->new cn.or15.cargoverse.menu.NaturalCargoSalesMenu(id,inventory,this),
            net.minecraft.network.chat.Component.translatable("screen.cargoverse.cargo_sales.title")),worldPosition);
        if(player.containerMenu instanceof cn.or15.cargoverse.menu.NaturalCargoSalesMenu menu)menu.broadcastChanges();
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
        TradePointTerminalBindingService.trackLoaded(this);
        if (this.level instanceof ServerLevel) refreshDisplay();
        CargoDroneVisuals.syncClientFlight(this);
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
        tag.putString("BoxManufacturer", boxManufacturer);
        tag.putString("LoadingPointIds", loadingPointBindings());
        tag.putLong("UiRevision", this.uiRevision);
        tag.putInt("SelectedCargoIndex", this.selectedCargoIndex);
        tag.putDouble("RequestedUnits", this.requestedUnits);
    }

    @Override
    protected void loadAdditional(CompoundTag tag,
                                  HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.transferFlight = CargoDroneFlight.read(tag.getCompound("TransferFlight"));
        CargoDroneVisuals.syncClientFlight(this);
        this.tradePointId = TradePointIds.normalize(tag.getString("TradePointId"));
        this.boxManufacturer = tag.getString("BoxManufacturer");
        this.loadingPointIds = CargoLocatorService.parseBindings(
            tag.getString("LoadingPointIds"), CargoLocatorType.LOADING);
        this.uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        this.selectedCargoIndex = Math.max(0, tag.getInt("SelectedCargoIndex"));
        if (tag.contains("RequestedUnits")) {
            this.requestedUnits = ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(
                tag.getDouble("RequestedUnits"));
        }
        preview = CargoStructurePreviewSnapshot.readFromTag(tag.getCompound("ContainerPreview"));
        if (tag.contains("UiDisplay", Tag.TAG_COMPOUND)) {
            this.display = ContainerLoaderDisplaySnapshot.read(
                tag.getCompound("UiDisplay"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("UiDisplay", this.display.write());
        tag.put("TransferFlight",this.transferFlight.write());
        tag.put("ContainerPreview", preview.saveToTag());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshDisplay() {
        if (!(this.level instanceof ServerLevel serverLevel)) return;
        String manufacturer = cn.or15.cargoverse.trade.TradePointDefinitionResolver.resolveBound(serverLevel, tradePointId)
            .map(cn.or15.cargoverse.trade.TradePointDefinition::manufacturer).map(Object::toString).orElse("");
        boolean brandChanged = !manufacturer.equals(boxManufacturer);
        boxManufacturer = manufacturer;
        ContainerLoaderDisplaySnapshot next = scanDisplay(serverLevel);
        if (next.equals(this.display) && !brandChanged) return;
        if (next.containerId()!=display.containerId() || next.currentUnits()!=display.currentUnits()
            || next.containerMass()!=display.containerMass() || !next.loadedCargoGood().equals(display.loadedCargoGood())) {
            var asset=next.hasContainer()?cn.or15.cargoverse.cargo.CargoInstanceRepository.get(serverLevel).peekById(next.containerId()):null;
            preview=asset==null?CargoStructurePreviewSnapshot.EMPTY:
                CargoStructurePreviewSnapshot.read(serverLevel,asset);
        }
        this.display = next;
        this.uiRevision++;
        markUpdated();
    }

    private ContainerLoaderDisplaySnapshot scanDisplay(ServerLevel server) {
        if(!cn.or15.cargoverse.trade.TradePointRegistrationService.isActive(server,tradePointId())) {
            selection.clear();
            selectedCargoIndex=0;return ContainerLoaderDisplaySnapshot.EMPTY;
        }
        var asset = selectedContainer(server);
        var data=CargoDataReloadListener.INSTANCE.get();
        String key=selectedCargoKey(server);
        var kind=cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key);
        int step=1;double mass=0;String name="",affixes="";
        if(!ItemCargoKey.NONE.id().equals(key)) {
            if(kind==cn.or15.cargoverse.cargo.content.CargoKind.SOLID) {
                var good=data.good(ResourceLocation.parse(key)).orElse(null);
                if(good!=null) {step=good.measure().transferStep();mass=good.unitMass();name=good.displayName();affixes=good.transport().affixIdsRaw();}
            } else if(kind.isFluid()) {
                step=1000;var id=data.fluid(ResourceLocation.parse(key)).orElse(null);
                if(id!=null) {
                    var properties=data.fluidTransport(id.fluidId());
                    mass=properties.massPerBucket();affixes=properties.affixIdsRaw();name=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.core.registries.BuiltInRegistries.FLUID.get(id.fluidId()),1000).getHoverName().getString();
                }
            } else {
                var id=cn.or15.cargoverse.cargo.content.CargoSelectors.entityId(key);
                name=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(id).getDescription().getString();
                var properties=data.entityProperties(id).orElse(null);
                if(properties!=null) {mass=properties.transport().unitMass();affixes=properties.transport().affixIdsRaw();}
            }
        }
        var measure=new cn.or15.cargoverse.cargo.content.CargoMeasure(kind.unit(),step);
        var state=TradePointDayProcessor.recoveredState(server,tradePointId());
        var sale=state.sale(key).orElse(null);
        int stock=sale==null?0:sale.createInventory()?measure.availableNative(state.outputCargoUnits().getOrDefault(key,0d)):Integer.MAX_VALUE;
        int amount=measure.transferableAmount((int)requestedUnits,stock,Integer.MAX_VALUE);
        double signed=asset==null?1:ManufacturerTradeService.signedBuyModifier(server,tradePointId(),asset.ownerId());
        int price=0;
        if(sale!=null)try {price=measure.priceFor(amount,sale.unitPrice(),TradePointPricingService.currentBuyModifier(server,tradePointId(),key),signed);}
        catch(ArithmeticException overflow){price=Integer.MAX_VALUE;}
        return new ContainerLoaderDisplaySnapshot(asset==null?-1:asset.containerId(),asset==null?"":asset.displayName(),
            asset!=null&&asset.hasCargo()?asset.load().goodId():ItemCargoKey.NONE.id(),asset!=null&&asset.hasCargo()?asset.load().units():0,
            asset==null?0:asset.container().capacity(),asset==null?0:asset.totalMass(),0,key,name,affixes,stock,
            sale==null?0:sale.createInventory()?measure.availableNative(sale.capacityPerGood()):Integer.MAX_VALUE,
            mass,price,CurrencyService.displayAbbreviation(CurrencyService.DEFAULT_CURRENCY_ID),(int)requestedUnits,
            kind.measure().massFor(amount,mass),false,kind,step);
    }

    public boolean scanContainer() {
        if (!(level instanceof ServerLevel server) || !isWorldUiStructureValid()
            || !TradePointRegistrationService.isActive(server, tradePointId())) return false;
        selection.scan(server, operationPoints(server));
        refreshDisplay();
        return true;
    }

    public CargoContainerInstance selectedContainer(ServerLevel server) {
        return selection.current(server, center -> isWorldUiStructureValid()
            && TradePointRegistrationService.isActive(server, tradePointId())
            && operationPoints(server).stream().anyMatch(point -> CargoTerminalDetectionService.contains(point.bounds(), center)));
    }

    private List<CargoLocatorService.ResolvedLocator> operationPoints(ServerLevel server) {
        return CargoLocatorService.resolveAll(server, CargoLocatorType.LOADING, loadingPointIds, tradePointId());
    }

    private void markUpdated() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(),
                getBlockState(), 3);
        }
    }

}
