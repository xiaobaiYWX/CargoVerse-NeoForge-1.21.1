package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.cargo.CargoAffixHelper;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.locator.CargoOperationArea;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.CargoGood;
import cn.or15.cargoverse.trade.PlayerTradeTransactionService;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderWorldUi;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;
import cn.or15.cargoverse.worldui.terminal.ContainerLoaderWorldUi;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
    implements CargoOperationArea, PlayerTradePointBoundComponent {
    public static final int AREA_WIDTH = 16;
    public static final int AREA_HEIGHT = 8;
    public static final int AREA_DEPTH = 16;
    private static final int TERMINAL_DEPTH = 2;
    private static final int REFRESH_INTERVAL = 10;
    private UUID tradePointId;
    private long uiRevision;
    private long selectedContainerId = -1L;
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

    /** Fixed first-pass volume: 16x8x16, extending from the terminal rear. */
    @Override public AABB areaBounds() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(PlayerCargoTerminalBlock.FACING)
            ? state.getValue(PlayerCargoTerminalBlock.FACING) : Direction.NORTH;
        double half = AREA_WIDTH / 2.0D;
        double centerX = worldPosition.getX() + 0.5D;
        double centerZ = worldPosition.getZ() + 0.5D;
        double x0, x1, z0, z1;
        if (facing.getAxis() == Direction.Axis.Z) {
            x0 = centerX - half;
            x1 = centerX + half;
            if (facing == Direction.NORTH) {
                z0 = worldPosition.getZ() + TERMINAL_DEPTH;
                z1 = z0 + AREA_DEPTH;
            } else {
                z1 = worldPosition.getZ() - (TERMINAL_DEPTH - 1);
                z0 = z1 - AREA_DEPTH;
            }
        } else {
            z0 = centerZ - half;
            z1 = centerZ + half;
            if (facing == Direction.WEST) {
                x0 = worldPosition.getX() + TERMINAL_DEPTH;
                x1 = x0 + AREA_DEPTH;
            } else {
                x1 = worldPosition.getX() - (TERMINAL_DEPTH - 1);
                x0 = x1 - AREA_DEPTH;
            }
        }
        return new AABB(x0, worldPosition.getY(), z0, x1,
            worldPosition.getY() + AREA_HEIGHT, z1);
    }

    @Override public UUID tradePointId() { return tradePointId; }
    public boolean hasTradePointBinding() { return tradePointId != null; }
    public long uiRevision() { return uiRevision; }
    public long selectedContainerId() { return selectedContainerId; }
    public double requestedUnits() { return requestedUnits; }
    public ContainerLoaderDisplaySnapshot loaderDisplay() { return loaderDisplay; }
    public CargoUnloaderDisplaySnapshot unloaderDisplay() { return unloaderDisplay; }

    public PlayerTradePointBlockEntity core() {
        PlayerTradePointBlockEntity core = level instanceof ServerLevel serverLevel
            ? PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel,
                tradePointId) : null;
        return core != null && core.isBoundComponent(componentType(),
            worldPosition) ? core : null;
    }

    public boolean bindNearest(Player player) {
        if (!(level instanceof ServerLevel serverLevel) || player == null) return false;
        PlayerTradePointBlockEntity core = PlayerTradePointSavedData.get(
            serverLevel).nearest(serverLevel, worldPosition, player.getUUID(), 64.0D);
        if (core == null) return false;
        PlayerTradePointBlockEntity previous = core();
        if (previous != null && previous != core) {
            previous.unbindComponent(componentType(), worldPosition);
        }
        tradePointId = core.tradePointId();
        core.bindComponent(componentType(), worldPosition);
        selectedContainerId = -1L;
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
        tradePointId = null;
        selectedContainerId = -1L;
        loaderDisplay = ContainerLoaderDisplaySnapshot.EMPTY;
        unloaderDisplay = CargoUnloaderDisplaySnapshot.EMPTY;
        uiRevision++;
        markUpdated();
    }

    public boolean setRequestedUnits(double value) {
        double next = terminalType() == PlayerCargoTerminalType.LOADER
            ? ContainerLoaderWorldUi.AMOUNT_SLIDER.quantize(value)
            : CargoUnloaderWorldUi.AMOUNT_SLIDER.quantize(value);
        if (Math.abs(next - requestedUnits) < 1.0E-9D) return true;
        requestedUnits = next;
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedCargo(int delta) {
        if (terminalType() != PlayerCargoTerminalType.LOADER || delta == 0) return false;
        int count = PlayerTradeGoodCatalog.goods().size();
        if (count <= 1) return false;
        selectedCargoIndex = Math.floorMod(selectedCargoIndex
            + Integer.signum(delta), count);
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean changeSelectedContainer(int delta) {
        if (delta == 0 || !(level instanceof ServerLevel serverLevel)) return false;
        List<CargoContainerInstance> containers =
            PlayerTradeTransactionService.nearbyContainers(serverLevel, this);
        if (containers.size() <= 1) return false;
        int current = 0;
        for (int index = 0; index < containers.size(); index++) {
            if (containers.get(index).containerId() == selectedContainerId) {
                current = index;
                break;
            }
        }
        selectedContainerId = containers.get(Math.floorMod(current
            + Integer.signum(delta), containers.size())).containerId();
        uiRevision++;
        refreshDisplay();
        markUpdated();
        return true;
    }

    public boolean executeTransaction(ServerPlayer player) {
        PlayerTradePointBlockEntity core = core();
        if (player == null || core == null) return false;
        PlayerTradeTransactionService.Result result =
            PlayerTradeTransactionService.transact(player, core, this,
                selectedGoodId(), (int)Math.round(requestedUnits));
        player.displayClientMessage(result.message(), false);
        refreshDisplay();
        return result.success();
    }

    public String selectedGoodId() {
        CargoGoodDefinition good = PlayerTradeGoodCatalog.at(selectedCargoIndex);
        return good == null ? "" : good.id().toString();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (tradePointId != null
            && !PlayerTradePointSavedData.get(serverLevel).contains(tradePointId)) {
            // The core was removed while this terminal's chunk was unloaded.
            clearBinding();
            return;
        }
        refreshDisplay();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        tag.putLong("UiRevision", uiRevision);
        tag.putLong("SelectedContainerId", selectedContainerId);
        tag.putInt("SelectedCargoIndex", selectedCargoIndex);
        tag.putDouble("RequestedUnits", requestedUnits);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId") ? tag.getUUID("TradePointId") : null;
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        selectedContainerId = tag.contains("SelectedContainerId")
            ? tag.getLong("SelectedContainerId") : -1L;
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
        if (!(level instanceof ServerLevel serverLevel)) return;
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
        CargoGoodDefinition good = PlayerTradeGoodCatalog.at(selectedCargoIndex);
        String goodId = good == null ? "" : good.id().toString();
        var preview = PlayerTradeTransactionService.previewDisplay(level, core,
            this, goodId, requested, selectedContainerId);
        CargoContainerInstance container = preview.container();
        if (container == null) {
            selectedContainerId = -1L;
            return ContainerLoaderDisplaySnapshot.emptyWithRequestedUnits(requested);
        }
        selectedContainerId = container.containerId();
        PlayerTradeListing listing = core.listing(goodId);
        String affixes = good == null ? "" : CargoAffixHelper.serializeAffixIds(
            good.transportRequirements().stream()
                .map(spec -> spec.id().toString()).toList());
        int currentUnits = container.hasCargo() ? container.load().units() : 0;
        int capacity = preview.containerCapacity();
        double unitMass = good == null ? 0.0D : good.unitMass();
        String containerName = container.container().displayName().isBlank()
            ? container.containerDefinitionId() : container.container().displayName();
        return new ContainerLoaderDisplaySnapshot(container.containerId(),
            containerName, container.hasCargo()
                ? container.load().cargoGood() : CargoGood.NONE.id(),
            currentUnits, capacity, container.totalMass(),
            listing == null ? 0.0D : listing.averageIntegrity(),
            good == null ? CargoGood.NONE.id() : goodId,
            good == null ? "" : good.displayName(), affixes,
            listing == null ? 0 : listing.units(),
            listing == null ? 0 : listing.capacity(), unitMass,
            preview.price(), CurrencyService.displayAbbreviation(
                CurrencyService.DEFAULT_CURRENCY_ID), requested,
            unitMass * requested, currentUnits + (long)requested > capacity);
    }

    private CargoUnloaderDisplaySnapshot scanUnloader(ServerLevel level,
                                                        PlayerTradePointBlockEntity core) {
        int requested = (int)Math.round(requestedUnits);
        if (core == null) return CargoUnloaderDisplaySnapshot.empty(requested);
        var preview = PlayerTradeTransactionService.previewDisplay(level, core,
            this, "", requested, selectedContainerId);
        CargoContainerInstance container = preview.container();
        if (container == null) {
            selectedContainerId = -1L;
            return CargoUnloaderDisplaySnapshot.empty(requested);
        }
        selectedContainerId = container.containerId();
        String containerName = container.container().displayName().isBlank()
            ? container.containerDefinitionId() : container.container().displayName();
        if (!container.hasCargo()) {
            return new CargoUnloaderDisplaySnapshot(container.containerId(),
                containerName, CargoGood.NONE.id(), "", 0,
                container.container().capacity(), 0.0D, 1.0D, 0,
                CurrencyService.displayAbbreviation(
                    CurrencyService.DEFAULT_CURRENCY_ID), requested, false);
        }
        String goodId = container.load().goodId();
        CargoGoodDefinition good = CargoDataReloadListener.INSTANCE.get().good(
            net.minecraft.resources.ResourceLocation.tryParse(goodId)).orElse(null);
        PlayerTradeListing listing = core.listing(goodId);
        selectedCargoIndex = PlayerTradeGoodCatalog.indexOf(goodId);
        return new CargoUnloaderDisplaySnapshot(container.containerId(),
            containerName, container.load().cargoGood(),
            good == null ? container.load().cargoGood() : good.displayName(),
            container.load().units(), preview.containerCapacity(),
            listing == null ? 0.0D : listing.averageIntegrity(), 1.0D,
            preview.price(), CurrencyService.displayAbbreviation(
                CurrencyService.DEFAULT_CURRENCY_ID), requested, preview.allowed());
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }
}
