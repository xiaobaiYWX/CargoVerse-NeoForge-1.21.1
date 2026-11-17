package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoOption;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.PlayerTradeTransactionService;
import cn.or15.cargoverse.trade.PlayerTradeTransferSelector;
import cn.or15.cargoverse.trade.CargoTerminalDetectionService;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Player-operated cargo terminal and its server-authoritative surface UI. */
public final class PlayerCargoTerminalBlockEntity
    extends PlayerCargoTerminalSurfaceController
    implements cn.or15.cargoverse.playertrade.PlayerTradeAreaController {
    private static final int REFRESH_INTERVAL = 10;
    private UUID tradePointId;
    private UUID ownerId;
    private UUID areaId;
    private BlockPos[] areaCorners = new BlockPos[0];
    private long uiRevision;
    private int selectedCargoIndex;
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
        cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.reconcile(terminal);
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

    /** The elevated mast is visual only; its logical corner is on the terminal's base plane. */
    public BlockPos markerGroundPosition() {
        return PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT.position(worldPosition,
            getBlockState().getValue(PlayerCargoTerminalBlock.FACING));
    }
    public PlayerTradeAreaType areaType() {
        return terminalType() == PlayerCargoTerminalType.LOADER ? PlayerTradeAreaType.LOADING : PlayerTradeAreaType.UNLOADING;
    }
    public UUID areaId() { return areaId; }
    public BlockPos[] areaCorners() { return areaCorners.clone(); }
    public boolean isAreaFormed() { return areaId != null && areaCorners.length == 4; }
    public boolean isAreaUsable() { return cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.usable(this); }
    public void formArea(UUID id, BlockPos[] corners) {
        areaId = id; areaCorners = java.util.Arrays.stream(corners).map(BlockPos::immutable).toArray(BlockPos[]::new);
        if (level instanceof ServerLevel server && tradePointId != null)
            cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData.get(server).bind(id, tradePointId);
        uiRevision++; markUpdated();
    }
    public void clearArea(UUID expected) {
        if (expected != null && !expected.equals(areaId)) return;
        areaId = null; areaCorners = new BlockPos[0]; uiRevision++; markUpdated();
    }
    public void dissolveArea() {
        if (level instanceof ServerLevel server && areaId != null) {
            cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService.dissolve(server, areaId);
            if (areaId != null) clearArea(areaId);
        }
    }
    @Override public AABB areaBounds() {
        return isAreaFormed() ? cn.or15.cargoverse.playertrade.PlayerTradeAreaGeometry.bounds(areaCorners) : new AABB(worldPosition);
    }

    public PlayerCargoTerminalBlockEntity operationArea() {
        return isAreaUsable() && core() != null ? this : null;
    }

    @Override public UUID tradePointId() { return tradePointId; }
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
        if (isAreaFormed() && level instanceof ServerLevel server)
            cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData.get(server).bind(areaId, tradePointId);
        selectedCargoIndex = 0;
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
        if (isAreaFormed() && level instanceof ServerLevel server)
            cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData.get(server).unbind(areaId, tradePointId);
        tradePointId = null;
        ownerId = null;
        loaderDisplay = ContainerLoaderDisplaySnapshot.EMPTY;
        unloaderDisplay = CargoUnloaderDisplaySnapshot.EMPTY;
        uiRevision++;
        markUpdated();
    }

    public boolean setRequestedUnits(double value) {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return false;
        double next = terminalType() == PlayerCargoTerminalType.LOADER
            ? PlayerCargoTerminalWorldUi.AMOUNT_SLIDER.quantize(value)
            : CargoUnloaderWorldUi.AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - requestedUnits) < 1.0E-9D) return true;
        requestedUnits = next;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedCargo(int delta) {
        if (terminalType() != PlayerCargoTerminalType.LOADER || delta == 0
            || !(level instanceof ServerLevel serverLevel)) return false;
        var detected=cn.or15.cargoverse.trade.CargoTerminalDetectionService.detect(serverLevel,this);
        if(cn.or15.cargoverse.trade.LivingCargoService.handles(detected)) {
            int count=cn.or15.cargoverse.trade.LivingCargoService.select(core(),detected,false,selectedCargoIndex,false).count();
            if(count<=1)return false;selectedCargoIndex=Math.floorMod(selectedCargoIndex+Integer.signum(delta),count);refreshDisplay();markUpdated();return true;
        }
        if(cn.or15.cargoverse.trade.FluidCargoService.handles(detected)) {
            int count=cn.or15.cargoverse.trade.FluidCargoService.select(serverLevel,core(),"",detected,false,selectedCargoIndex,false).count();
            if(count<=1) return false; selectedCargoIndex=Math.floorMod(selectedCargoIndex+Integer.signum(delta),count); refreshDisplay(); markUpdated(); return true;
        }
        int count = PlayerTradeTransferSelector.select(serverLevel, core(),
            this, selectedCargoIndex, false)
            .cargoCount();
        if (count <= 1) return false;
        selectedCargoIndex = Math.floorMod(selectedCargoIndex
            + Integer.signum(delta), count);
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean executeTransaction(ServerPlayer player) {
        if (!PlayerTradeFacilityAccess.requireStatic(player, worldPosition)) return false;
        if (!isAreaUsable()) {
            if (player != null) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.cargoverse.player_trade_point.reason.area_incomplete"), true);
            return false;
        }
        refreshDisplay();
        if (terminalType() == PlayerCargoTerminalType.LOADER) {
            refreshDisplay();
            return cn.or15.cargoverse.trade.CargoTransferOrderService.openLoading(player, this);
        }
        PlayerTradePointBlockEntity core = core();
        if (player == null || core == null) return false;
        if(cn.or15.cargoverse.cargo.content.CargoSelectors.kind(unloaderDisplay.cargoGood())!=cn.or15.cargoverse.cargo.content.CargoKind.SOLID) return cn.or15.cargoverse.trade.CargoTransferOrderService.openUnloading(player,this);
        var detected = level instanceof ServerLevel server ? CargoTerminalDetectionService.detect(server, this) : null;
        if (detected != null && !cn.or15.cargoverse.trade.CargoTransferOrderService.availableForImmediateTransfer(player.serverLevel(), detected.containerId())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                "message.cargoverse.player_trade_point.reason.asset_busy"), true);
            return false;
        }
        PlayerTradeTransactionService.Result result =
            PlayerTradeTransactionService.transact(player, core, this,
                selectedGoodId(), (int)Math.round(requestedUnits));
        player.displayClientMessage(result.message(), false);
        refreshDisplay();
        return result.success();
    }

    public void refreshTransferDisplay() { refreshDisplay(); }

    public String selectedGoodId() {
        return loaderDisplay.hasCargo() ? loaderDisplay.cargoGood() : "";
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        // Neighbor block entities may not have received onLoad yet; defer live
        // corner checks to the existing short-cycle server tick.
        if (isAreaFormed() && cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData.get(serverLevel).entry(areaId) == null)
            clearArea(areaId);
        cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork.get(serverLevel).reconcile(serverLevel, this);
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
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        tag.putLong("UiRevision", uiRevision);
        tag.putInt("SelectedCargoIndex", selectedCargoIndex);
        tag.putDouble("RequestedUnits", requestedUnits);
        if (isAreaFormed()) {
            tag.putUUID("AreaId", areaId);
            tag.putLongArray("AreaCorners", java.util.Arrays.stream(areaCorners).mapToLong(BlockPos::asLong).toArray());
        }
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId") ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        long[] corners = tag.getLongArray("AreaCorners");
        areaId = tag.hasUUID("AreaId") && corners.length == 4 ? tag.getUUID("AreaId") : null;
        areaCorners = areaId == null ? new BlockPos[0] : java.util.Arrays.stream(corners).mapToObj(BlockPos::of).toArray(BlockPos[]::new);
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        selectedCargoIndex = Math.max(0, tag.getInt("SelectedCargoIndex"));
        if (tag.contains("RequestedUnits")) {
            requestedUnits = Math.clamp(tag.getDouble("RequestedUnits"), 1.0D, 100.0D);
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
        tag.put("LoaderDisplay", loaderDisplay.write());
        tag.put("UnloaderDisplay", unloaderDisplay.write());
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void refreshDisplay() {
        if (!(level instanceof ServerLevel serverLevel)
            || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        PlayerTradePointBlockEntity core = core();
        ContainerLoaderDisplaySnapshot nextLoader = loaderDisplay;
        CargoUnloaderDisplaySnapshot nextUnloader = unloaderDisplay;
        if (terminalType() == PlayerCargoTerminalType.LOADER) {
            nextLoader = scanLoader(serverLevel, core);
        } else {
            nextUnloader = scanUnloader(serverLevel, core);
        }
        if (nextLoader.equals(loaderDisplay) && nextUnloader.equals(unloaderDisplay)) return;
        loaderDisplay = nextLoader;
        unloaderDisplay = nextUnloader;
        uiRevision++;
        markUpdated();
    }

    private ContainerLoaderDisplaySnapshot scanLoader(ServerLevel level,
                                                        PlayerTradePointBlockEntity core) {
        int requested = (int)Math.round(requestedUnits);
        if (core == null) return ContainerLoaderDisplaySnapshot
            .emptyWithRequestedUnits(requested);
        var detected=cn.or15.cargoverse.trade.CargoTerminalDetectionService.detect(level,this);
        if(cn.or15.cargoverse.trade.LivingCargoService.handles(detected)) {
            var choice=cn.or15.cargoverse.trade.LivingCargoService.select(core,detected,false,selectedCargoIndex,false);selectedCargoIndex=choice.index();
            return cn.or15.cargoverse.trade.LivingCargoService.loaderDisplay(level,core,detected,selectedCargoIndex,requested);
        }
        if(cn.or15.cargoverse.trade.FluidCargoService.handles(detected)) {
            var choice=cn.or15.cargoverse.trade.FluidCargoService.select(level,core,"",detected,false,selectedCargoIndex,false); selectedCargoIndex=choice.index();
            return cn.or15.cargoverse.trade.FluidCargoService.loaderDisplay(level,core,"",detected,selectedCargoIndex,requested);
        }
        var selection = PlayerTradeTransferSelector.select(level, core, this,
            selectedCargoIndex, false);
        CargoContainerInstance selectedContainer = selection.container();
        selectedCargoIndex = selection.cargoIndex();
        ItemCargoOption good = selection.good();
        String goodId = good == null ? "" : good.id().toString();
        if (selectedContainer == null) {
            return loaderWithoutContainer(core, good, requested);
        }
        var preview = PlayerTradeTransactionService.previewDisplay(level, core,
            this, goodId, requested);
        CargoContainerInstance container = preview.container();
        if (container == null) {
            return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(requested);
        }
        PlayerTradeListing listing = core.listing(goodId);
        String affixes = good == null ? "" : good.transport().affixIdsRaw();
        int currentUnits = container.hasCargo() ? container.load().units() : 0;
        int capacity = preview.containerCapacity();
        double unitMass = good == null ? 0.0D : good.unitMass();
        String containerName = container.displayName();
        return new ContainerLoaderDisplaySnapshot(container.containerId(),
            containerName, container.hasCargo()
                ? container.load().cargoGood() : ItemCargoKey.NONE.id(),
            currentUnits, capacity, container.totalMass(),
            1.0D,
            good == null ? ItemCargoKey.NONE.id() : goodId,
            good == null ? "" : good.displayName(), affixes,
            listing == null ? 0 : listing.units(),
            listing == null ? 0 : listing.capacity(), unitMass,
            preview.price(), CurrencyService.displayAbbreviation(
                CurrencyService.DEFAULT_CURRENCY_ID), requested,
            good==null?0:good.transport().massFor(preview.amount()), false).withOperationStep(good==null?1:good.measure().transferStep());
    }

    private static ContainerLoaderDisplaySnapshot loaderWithoutContainer(
        PlayerTradePointBlockEntity core, ItemCargoOption good,
        int requested) {
        if (good == null) {
            return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(
                requested);
        }
        String goodId = good.id().toString();
        PlayerTradeListing listing = core.listing(goodId);
        String affixes = good.transport().affixIdsRaw();
        int price = listing == null ? 0 : (int)Math.min(Integer.MAX_VALUE,
            requested * (long)listing.salePrice());
        return new ContainerLoaderDisplaySnapshot(-1L, "",
            ItemCargoKey.NONE.id(), 0, 0, 0.0D,
            1.0D, goodId,
            good.displayName(), affixes, listing == null ? 0 : listing.units(),
            listing == null ? 0 : listing.capacity(), good.unitMass(), price,
            CurrencyService.displayAbbreviation(
                CurrencyService.DEFAULT_CURRENCY_ID), requested,
            good.measure().massFor(good.measure().transferableAmount(requested,listing==null?0:listing.units(),Integer.MAX_VALUE),good.unitMass()), false).withOperationStep(good.measure().transferStep());
    }

    private CargoUnloaderDisplaySnapshot scanUnloader(ServerLevel level,
                                                        PlayerTradePointBlockEntity core) {
        int requested = (int)Math.round(requestedUnits);
        if (core == null) return CargoUnloaderDisplaySnapshot.empty(requested);
        var detected = CargoTerminalDetectionService.detect(level, this);
        if (cn.or15.cargoverse.trade.LivingCargoService.handles(detected)) return cn.or15.cargoverse.trade.LivingCargoService.unloaderDisplay(level,core,detected,requested);
        if (cn.or15.cargoverse.trade.FluidCargoService.handles(detected)) return cn.or15.cargoverse.trade.FluidCargoService.unloaderDisplay(level,core,"",detected,requested);
        var preview = PlayerTradeTransactionService.previewDisplay(level, core,
            this, "", requested);
        CargoContainerInstance container = preview.container();
        if (container == null) {
            return CargoUnloaderDisplaySnapshot.empty(requested);
        }
        String containerName = container.displayName();
        if (!container.hasCargo()) {
            return new CargoUnloaderDisplaySnapshot(container.containerId(),
                containerName, ItemCargoKey.NONE.id(), "", 0,
                container.container().capacity(), 0.0D, 1.0D, 0,
                CurrencyService.displayAbbreviation(
                    CurrencyService.DEFAULT_CURRENCY_ID), requested, false);
        }
        String goodId = container.load().goodId();
        ItemCargoOption good = CargoDataReloadListener.INSTANCE.get().good(
            net.minecraft.resources.ResourceLocation.tryParse(goodId)).orElse(null);
        PlayerTradeListing listing = core.listing(goodId);
        return new CargoUnloaderDisplaySnapshot(container.containerId(),
            containerName, container.load().cargoGood(),
            good == null ? container.load().cargoGood() : good.displayName(),
            container.load().units(), preview.containerCapacity(),
            1.0D, 1.0D,
            preview.price(), CurrencyService.displayAbbreviation(
                CurrencyService.DEFAULT_CURRENCY_ID), requested, preview.allowed()).withOperationStep(container.load().content().measure().transferStep());
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
