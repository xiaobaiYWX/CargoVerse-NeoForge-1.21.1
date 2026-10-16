package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.network.OpenPlayerTradeBeaconSettingsPacket;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradeWarehouseInventory;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.PlayerTradeTransactionService;
import cn.or15.cargoverse.trade.PlayerTradeTransferSelector;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTransferSnapshot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/** Bound auxiliary terminal for one player-operated trade point. */
public final class PlayerTradePointAuxiliaryBlockEntity
    extends PlayerTradePointAuxiliarySurfaceController
    implements MenuProvider, PlayerTradePointBoundComponent {
    private static final int MAX_SYNCED_ROWS = 128;
    private static final float BEACON_ROTATION_DEGREES_PER_TICK = 1.5F;
    private UUID tradePointId;
    private UUID ownerId;
    private String ownerName = "";
    private long uiRevision;
    private int page;
    private boolean saleMode;
    private String beaconBroadcastName = "";
    private boolean beaconBroadcasting = true;
    private float beaconRotorPausedAngle;
    private long beaconRotorStartedAt;
    private List<PlayerWarehouseRow> warehouseRows = List.of();
    private boolean warehouseUnloading;
    private int warehouseCargoIndex;
    private double warehouseRequestedUnits = 1.0D;
    private PlayerWarehouseTransferSnapshot warehouseTransfer =
        PlayerWarehouseTransferSnapshot.EMPTY;
    private final PlayerTradeWarehouseInventory warehouseInventory =
        new PlayerTradeWarehouseInventory();

    public PlayerTradePointAuxiliaryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(), pos, state);
    }

    @Override public PlayerTradePointComponentType componentType() {
        if (getBlockState().getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            return PlayerTradePointComponentType.INFORMATION_CABINET;
        }
        if (getBlockState().getBlock() instanceof PlayerWarehouseTerminalBlock) {
            return PlayerTradePointComponentType.INVENTORY_TERMINAL;
        }
        return getBlockState().getBlock() instanceof PlayerTradeBeaconBlock
            ? PlayerTradePointComponentType.BEACON
            : PlayerTradePointComponentType.INVENTORY_TERMINAL;
    }

    @Override public UUID tradePointId() {
        return tradePointId;
    }

    @Override public UUID ownerId() { return ownerId; }

    public boolean hasWarehouseStock() {
        return isWarehouseTerminal() && warehouseInventory.hasStock();
    }

    public PlayerTradeListing warehouseListing(String goodId) {
        return isWarehouseTerminal() ? warehouseInventory.listing(goodId)
            : null;
    }

    public List<PlayerTradeListing> warehouseListingSnapshot() {
        return isWarehouseTerminal() ? warehouseInventory.snapshot()
            : List.of();
    }

    public void putWarehouseListing(PlayerTradeListing listing) {
        if (!isWarehouseTerminal() || listing == null
            || listing.cargoGoodId().isBlank()) return;
        PlayerTradeListing previous = warehouseInventory.put(listing);
        markUpdated();
        PlayerTradePointBlockEntity bound = core();
        if (bound != null) bound.onWarehouseListingChanged(previous, listing);
    }

    /** Permanently discards all abstract cargo and restores terminal defaults. */
    public boolean destroyWarehouseInventory(ServerPlayer player) {
        PlayerTradePointBlockEntity bound = core();
        if (!isWarehouseTerminal() || bound == null
            || !bound.isOwner(player)) {
            if (player != null) player.displayClientMessage(
                Component.translatable(
                    "message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        clearWarehouseInventory();
        bound.onWarehouseInventoryDestroyed();
        refreshWarehouse();
        refreshWarehouseTransfer();
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_inventory.destroyed"), true);
        return true;
    }

    /** Called before the controller and its remaining placeholder blocks vanish. */
    public void onWarehouseTerminalRemoved() {
        PlayerTradePointBlockEntity bound = core();
        if (isWarehouseTerminal()) {
            clearWarehouseInventory();
            if (bound != null) bound.onWarehouseInventoryDestroyed();
        }
        unbind();
    }

    private void clearWarehouseInventory() {
        warehouseInventory.clear();
        page = 0;
        saleMode = false;
        warehouseUnloading = false;
        warehouseCargoIndex = 0;
        warehouseRequestedUnits = 1.0D;
        warehouseRows = List.of();
        warehouseTransfer = PlayerWarehouseTransferSnapshot.EMPTY;
        uiRevision++;
        markUpdated();
    }

    public boolean importLegacyWarehouse(
        Collection<PlayerTradeListing> listings) {
        if (!isWarehouseTerminal()
            || !warehouseInventory.replaceIfEmpty(listings)) return false;
        markUpdated();
        return true;
    }

    public boolean warehouseContentEquals(
        Collection<PlayerTradeListing> listings) {
        return isWarehouseTerminal()
            && warehouseInventory.contentEquals(listings);
    }

    private boolean isWarehouseTerminal() {
        return componentType()
            == PlayerTradePointComponentType.INVENTORY_TERMINAL;
    }

    public PlayerTradePointBlockEntity core() {
        PlayerTradePointBlockEntity core = level instanceof ServerLevel serverLevel
            ? PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel,
                tradePointId) : null;
        return core != null && core.isBoundComponent(componentType(),
            worldPosition) ? core : null;
    }

    public boolean bindTo(PlayerTradePointBlockEntity next) {
        if (next == null || tradePointId != null
            || !next.bindComponent(componentType(), worldPosition)) return false;
        ServerLevel serverLevel = level instanceof ServerLevel server
            ? server : null;
        if (serverLevel == null) {
            next.unbindComponent(componentType(), worldPosition);
            return false;
        }
        tradePointId = next.tradePointId();
        ownerId = next.ownerId();
        ownerName = next.ownerDisplayName();
        if (componentType() == PlayerTradePointComponentType.BEACON
            && beaconBroadcastName.isBlank()) {
            beaconBroadcastName = defaultBeaconName(next);
        }
        refreshWarehouse();
        refreshWarehouseTransfer();
        markUpdated();
        if (componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.update(serverLevel, this);
        }
        return true;
    }

    public void unbind() {
        PlayerTradePointBlockEntity bound = core();
        if (bound != null) {
            bound.unbindComponent(componentType(), worldPosition);
        }
        tradePointId = null;
        ownerId = null;
        ownerName = "";
        warehouseRows = List.of();
        warehouseTransfer = PlayerWarehouseTransferSnapshot.EMPTY;
        page = 0;
        uiRevision++;
        markUpdated();
        refreshBeaconMarker();
    }

    public void clearBindingFromCore(UUID coreId) {
        if (coreId == null || !coreId.equals(tradePointId)) return;
        tradePointId = null;
        ownerId = null;
        ownerName = "";
        warehouseRows = List.of();
        warehouseTransfer = PlayerWarehouseTransferSnapshot.EMPTY;
        page = 0;
        uiRevision++;
        markUpdated();
        refreshBeaconMarker();
    }

    private void refreshBeaconMarker() {
        if (level instanceof ServerLevel serverLevel
            && componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.update(serverLevel, this);
        }
    }

    private boolean requireBeaconAccess(ServerPlayer player) {
        if (player == null || componentType() != PlayerTradePointComponentType.BEACON) return false;
        if (tradePointId == null) return true;
        var bound = core();
        return bound != null && bound.requireManagementAccess(player);
    }

    public String markerName() {
        if (!beaconBroadcastName.isBlank()) return beaconBroadcastName;
        PlayerTradePointBlockEntity bound = core();
        return bound == null ? defaultBeaconName(null)
            : defaultBeaconName(bound);
    }

    public boolean beaconBroadcasting() { return beaconBroadcasting; }

    public float beaconRotorAngle(float partialTick) {
        if (!beaconBroadcasting || level == null) {
            return normalizeAngle(beaconRotorPausedAngle);
        }
        return normalizeAngle(beaconRotorPausedAngle
            + (level.getGameTime() + partialTick - beaconRotorStartedAt)
                * BEACON_ROTATION_DEGREES_PER_TICK);
    }

    public boolean toggleBeaconBroadcast(ServerPlayer player) {
        if (!requireBeaconAccess(player)) return false;
        if (beaconBroadcasting) {
            beaconRotorPausedAngle = beaconRotorAngle(0.0F);
            beaconBroadcasting = false;
        } else {
            beaconRotorStartedAt = level == null ? 0L : level.getGameTime();
            beaconBroadcasting = true;
        }
        uiRevision++;
        markUpdated();
        PlayerTradePointBeaconSync.setBroadcasting(player.serverLevel(), this);
        return true;
    }

    public boolean openBeaconSettings(ServerPlayer player) {
        if (!requireBeaconAccess(player)) return false;
        PacketDistributor.sendToPlayer(player,
            new OpenPlayerTradeBeaconSettingsPacket(worldPosition,
                markerName()));
        return true;
    }

    public boolean updateBeaconBroadcastName(ServerPlayer player,
                                              String value) {
        PlayerTradePointBlockEntity bound = core();
        if (!requireBeaconAccess(player)) return false;
        String normalized = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(value);
        if (normalized.isBlank()) normalized = defaultBeaconName(bound);
        if (normalized.equals(beaconBroadcastName)) return false;
        beaconBroadcastName = normalized;
        uiRevision++;
        markUpdated();
        PlayerTradePointBeaconSync.setBroadcasting(player.serverLevel(), this);
        return true;
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (tradePointId != null && !PlayerTradePointSavedData.get(serverLevel).contains(tradePointId)) {
            // The core was removed while this component's chunk was unloaded.
            clearBindingFromCore(tradePointId);
            return;
        }
        if (tradePointId != null && ownerId == null) {
            ownerId = PlayerTradePointSavedData.get(serverLevel).ownerOf(
                tradePointId);
        }
        if (componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.register(serverLevel, this);
        }
        if (componentType()
            == PlayerTradePointComponentType.INVENTORY_TERMINAL) {
            refreshWarehouse();
            refreshWarehouseTransfer();
        }
    }

    @Override public Component getDisplayName() {
        return Component.translatable(componentType()
            == PlayerTradePointComponentType.INVENTORY_TERMINAL
            ? "screen.cargoverse.player_trade_inventory.title"
            : componentType() == PlayerTradePointComponentType.INFORMATION_CABINET
                ? "block.cargoverse.player_warehouse_information_cabinet"
                : "block.cargoverse.player_trade_beacon");
    }

    @Override public AbstractContainerMenu createMenu(int containerId,
                                                       Inventory inventory,
                                                       Player player) {
        if (componentType()
            != PlayerTradePointComponentType.INVENTORY_TERMINAL) return null;
        return new PlayerTradeInventoryMenu(containerId, inventory, this);
    }

    public static void serverTick(net.minecraft.world.level.Level level,
                                  BlockPos pos, BlockState state,
                                  PlayerTradePointAuxiliaryBlockEntity terminal) {
        if (level instanceof ServerLevel serverLevel
            && terminal.componentType() == PlayerTradePointComponentType.BEACON
            && (level.getGameTime() + pos.asLong()) % 20L == 0L) {
            PlayerTradePointBeaconSync.register(serverLevel, terminal);
            return;
        }
        if (!(level instanceof ServerLevel)
            || (terminal.componentType()
                != PlayerTradePointComponentType.INVENTORY_TERMINAL
                && terminal.componentType()
                    != PlayerTradePointComponentType.INFORMATION_CABINET)
            || (level.getGameTime() + pos.asLong()) % 20L != 0L) return;
        terminal.refreshWarehouse();
        if (terminal.componentType()
            == PlayerTradePointComponentType.INVENTORY_TERMINAL) {
            terminal.refreshWarehouseTransfer();
        }
    }

    public long uiRevision() { return uiRevision; }
    public int page() { return PlayerWarehousePaging.clampPage(page,
        visibleWarehouseRows().size()); }
    public boolean saleMode() { return saleMode; }
    public List<PlayerWarehouseRow> warehouseRows() { return warehouseRows; }
    public boolean warehouseUnloading() { return warehouseUnloading; }
    public double warehouseRequestedUnits() { return warehouseRequestedUnits; }
    public PlayerWarehouseTransferSnapshot warehouseTransfer() {
        return warehouseTransfer;
    }

    public boolean changeWarehouseCargo(ServerPlayer player, int delta) {
        PlayerTradePointBlockEntity bound = core();
        int count = warehouseSelection(bound).cargoCount();
        if (componentType()
            != PlayerTradePointComponentType.INVENTORY_TERMINAL
            || bound == null || !bound.requireManagementAccess(player) || delta == 0
            || count <= 1) return false;
        warehouseCargoIndex = Math.floorMod(warehouseCargoIndex
            + Integer.signum(delta), count);
        uiRevision++;
        refreshWarehouseTransfer();
        markUpdated();
        return true;
    }

    public boolean toggleWarehouseMode(ServerPlayer player) {
        PlayerTradePointBlockEntity bound = core();
        if (componentType()
            != PlayerTradePointComponentType.INVENTORY_TERMINAL
            || bound == null || !bound.requireManagementAccess(player)) return false;
        warehouseUnloading = !warehouseUnloading;
        warehouseCargoIndex = 0;
        uiRevision++;
        refreshWarehouseTransfer();
        markUpdated();
        return true;
    }

    public boolean setWarehouseRequestedUnits(ServerPlayer player,
                                               double value) {
        PlayerTradePointBlockEntity bound = core();
        if (componentType()
            != PlayerTradePointComponentType.INVENTORY_TERMINAL
            || bound == null || !bound.requireManagementAccess(player)) return false;
        double next = PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.quantize(
            value);
        if (Math.abs(next - warehouseRequestedUnits) < 1.0E-9D) return true;
        warehouseRequestedUnits = next;
        uiRevision++;
        refreshWarehouseTransfer();
        markUpdated();
        return true;
    }

    public boolean executeWarehouseTransfer(ServerPlayer player) {
        PlayerTradePointBlockEntity bound = core();
        if (bound == null || !bound.requireManagementAccess(player)) {
            return false;
        }
        PlayerCargoTerminalBlockEntity areaTerminal = warehouseAreaTerminal(
            bound);
        if (areaTerminal == null) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.reason.not_found"),
                true);
            return false;
        }
        refreshWarehouseTransfer();
        String goodId = warehouseTransfer.cargoGoodId();
        if (goodId.isBlank()) return false;
        var result = PlayerTradeTransactionService.transactManagementWarehouse(
            player, bound, areaTerminal, warehouseUnloading,
            goodId, (int)Math.round(warehouseRequestedUnits));
        player.displayClientMessage(result.message(), false);
        refreshWarehouse();
        refreshWarehouseTransfer();
        return result.success();
    }

    /** Executes only when the dedicated button matches the selected mode. */
    public boolean executeWarehouseTransfer(ServerPlayer player,
                                            boolean unloading) {
        if (warehouseUnloading != unloading) return false;
        return executeWarehouseTransfer(player);
    }

    public boolean changePage(int delta) {
        int count = PlayerWarehousePaging.pageCount(
            visibleWarehouseRows().size());
        if (delta == 0 || count <= 1) return false;
        page = Math.floorMod(page() + Integer.signum(delta), count);
        uiRevision++;
        markUpdated();
        return true;
    }

    public boolean selectSaleMode(boolean sale) {
        if (saleMode == sale) return false;
        saleMode = sale;
        page = 0;
        uiRevision++;
        markUpdated();
        return true;
    }

    public boolean openSettings(net.minecraft.server.level.ServerPlayer player) {
        PlayerTradePointBlockEntity bound = core();
        if (bound == null || !bound.requireManagementAccess(player)) return false;
        refreshWarehouse();
        player.openMenu(this, worldPosition);
        return true;
    }

    /** Refresh immediately instead of waiting for the next terminal tick. */
    public void refreshWarehouseSnapshot() {
        refreshWarehouse();
    }

    private List<PlayerWarehouseRow> visibleWarehouseRows() {
        return warehouseRows.stream().filter(row -> saleMode
            ? row.salesEnabled() : row.purchasesEnabled()).toList();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        tag.putString("OwnerName", ownerName);
        tag.putLong("UiRevision", uiRevision);
        tag.putInt("Page", page());
        tag.putBoolean("SaleMode", saleMode);
        tag.putBoolean("WarehouseUnloading", warehouseUnloading);
        tag.putInt("WarehouseCargoIndex", warehouseCargoIndex);
        tag.putDouble("WarehouseRequestedUnits", warehouseRequestedUnits);
        tag.putString("BeaconBroadcastName", beaconBroadcastName);
        tag.putBoolean("BeaconBroadcasting", beaconBroadcasting);
        tag.putFloat("BeaconRotorPausedAngle", beaconRotorPausedAngle);
        tag.putLong("BeaconRotorStartedAt", beaconRotorStartedAt);
        if (isWarehouseTerminal() && !warehouseInventory.isEmpty()) {
            tag.put("WarehouseListings", warehouseInventory.write());
        }
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        ownerName = tag.getString("OwnerName");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        page = Math.max(0, tag.getInt("Page"));
        saleMode = tag.getBoolean("SaleMode");
        warehouseUnloading = tag.getBoolean("WarehouseUnloading");
        warehouseCargoIndex = Math.max(0,
            tag.getInt("WarehouseCargoIndex"));
        warehouseRequestedUnits = tag.contains("WarehouseRequestedUnits")
            ? Math.clamp(tag.getDouble("WarehouseRequestedUnits"), 1.0D,
                100.0D) : 1.0D;
        beaconBroadcastName = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(tag.getString("BeaconBroadcastName"));
        beaconBroadcasting = !tag.contains("BeaconBroadcasting")
            || tag.getBoolean("BeaconBroadcasting");
        beaconRotorPausedAngle = normalizeAngle(
            tag.getFloat("BeaconRotorPausedAngle"));
        beaconRotorStartedAt = Math.max(0L,
            tag.getLong("BeaconRotorStartedAt"));
        warehouseInventory.read(tag, "WarehouseListings");
        if (tag.contains("WarehouseRows", Tag.TAG_LIST)) {
            warehouseRows = readRows(tag.getList("WarehouseRows",
                Tag.TAG_COMPOUND));
        }
        if (tag.contains("WarehouseTransfer", Tag.TAG_COMPOUND)) {
            warehouseTransfer = PlayerWarehouseTransferSnapshot.read(
                tag.getCompound("WarehouseTransfer"));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.remove("WarehouseListings");
        tag.put("WarehouseRows", writeRows(warehouseRows));
        tag.put("WarehouseTransfer", warehouseTransfer.write());
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshWarehouse() {
        if (!(level instanceof ServerLevel)) return;
        PlayerTradePointBlockEntity bound = core();
        List<PlayerWarehouseRow> next = new ArrayList<>();
        if (bound != null) {
            for (var good : PlayerTradeGoodCatalog.goods()) {
                PlayerTradeListing listing = bound.listing(good.id().toString());
                if (listing == null) listing = PlayerTradeListing.defaults(
                    good.id().toString(), good.baseValue());
                next.add(PlayerWarehouseRow.fromListing(listing));
                if (next.size() >= MAX_SYNCED_ROWS) break;
            }
        }
        List<PlayerWarehouseRow> immutable = List.copyOf(next);
        if (immutable.equals(warehouseRows)) return;
        warehouseRows = immutable;
        page = PlayerWarehousePaging.clampPage(page,
            visibleWarehouseRows().size());
        uiRevision++;
        markUpdated();
    }

    private void refreshWarehouseTransfer() {
        if (!(level instanceof ServerLevel serverLevel)
            || componentType()
                != PlayerTradePointComponentType.INVENTORY_TERMINAL) return;
        PlayerTradePointBlockEntity bound = core();
        PlayerCargoTerminalBlockEntity areaTerminal = warehouseAreaTerminal(
            bound);
        var selection = PlayerTradeTransferSelector.select(serverLevel, bound,
            areaTerminal, warehouseCargoIndex,
            warehouseUnloading, true);
        CargoContainerInstance container = selection.container();
        CargoGoodDefinition good = selection.good();
        warehouseCargoIndex = selection.cargoIndex();
        int count = selection.cargoCount();
        String goodId = selection.cargoGoodId();
        PlayerTradeListing listing = bound == null ? null
            : bound.listing(goodId);
        var preview = areaTerminal == null || good == null
            ? PlayerTradeTransactionService.Preview.EMPTY
            : PlayerTradeTransactionService.previewManagementWarehouse(serverLevel,
                bound, areaTerminal, warehouseUnloading, goodId,
                (int)Math.round(warehouseRequestedUnits));
        String containerName = container == null ? ""
            : container.displayName();
        double containerIntegrity = container != null && container.hasCargo()
            ? container.load().integrityRatio() : 1.0D;
        int containerUnits = container != null && container.hasCargo()
            ? container.load().units() : 0;
        int containerCapacity = container == null ? 0
            : container.hasCargo()
                ? container.container().capacityFor(container.load().goodId())
                : good == null ? container.container().capacity()
                    : container.container().capacityFor(goodId);
        String reason = container == null ? "not_found"
            : good == null ? warehouseUnloading ? "empty" : "stock_empty"
                : preview.reason();
        PlayerWarehouseTransferSnapshot next = new
            PlayerWarehouseTransferSnapshot(containerName, goodId,
                warehouseCargoIndex,
                count, listing == null ? 0 : listing.units(),
                PlayerTradeListing.MAX_CAPACITY,
                listing == null ? 1.0D : listing.averageIntegrity(),
                containerUnits, containerCapacity,
                containerIntegrity,
                listing == null ? 0 : listing.saleReserveUnits(),
                listing == null ? 0 : listing.purchaseTargetUnits(),
                (int)Math.round(warehouseRequestedUnits),
                warehouseUnloading, container != null,
                good != null && preview.allowed(), reason);
        if (next.equals(warehouseTransfer)) return;
        warehouseTransfer = next;
        uiRevision++;
        markUpdated();
    }

    private PlayerTradeTransferSelector.Selection warehouseSelection(
        PlayerTradePointBlockEntity bound) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return PlayerTradeTransferSelector.empty();
        }
        return PlayerTradeTransferSelector.select(serverLevel, bound,
            warehouseAreaTerminal(bound), warehouseCargoIndex,
            warehouseUnloading, true);
    }

    private PlayerCargoTerminalBlockEntity warehouseAreaTerminal(
        PlayerTradePointBlockEntity bound) {
        if (!(level instanceof ServerLevel serverLevel) || bound == null) {
            return null;
        }
        PlayerTradePointComponentType type = warehouseUnloading
            ? PlayerTradePointComponentType.UNLOADER
            : PlayerTradePointComponentType.LOADER;
        BlockPos pos = bound.componentPosition(type);
        if (pos == null || !serverLevel.getChunkSource().hasChunk(
            pos.getX() >> 4, pos.getZ() >> 4)) return null;
        return serverLevel.getBlockEntity(pos)
            instanceof PlayerCargoTerminalBlockEntity terminal
            && terminal.terminalType() == (warehouseUnloading
                ? PlayerCargoTerminalType.UNLOADER
                : PlayerCargoTerminalType.LOADER)
            && bound.isBoundComponent(type, pos) ? terminal : null;
    }

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private String defaultBeaconName(PlayerTradePointBlockEntity bound) {
        if (bound != null && !bound.tradePointDisplayName().isBlank()) {
            return bound.tradePointDisplayName();
        }
        return ownerName.isBlank() ? "Beacon"
            : ownerName + " Trade Point";
    }

    private static float normalizeAngle(double angle) {
        return (float) Math.floorMod((long) Math.floor(angle * 1000.0D),
            360_000L) / 1000.0F;
    }

    private static ListTag writeRows(List<PlayerWarehouseRow> rows) {
        ListTag list = new ListTag();
        for (PlayerWarehouseRow row : rows) {
            CompoundTag entry = new CompoundTag();
            entry.putString("CargoGood", row.cargoGoodId());
            entry.putInt("Units", row.units());
            entry.putInt("Capacity", row.capacity());
            entry.putDouble("Integrity", row.averageIntegrity());
            entry.putInt("PurchasePrice", row.purchasePrice());
            entry.putInt("SalePrice", row.salePrice());
            entry.putInt("SaleReserveUnits", row.saleReserveUnits());
            entry.putInt("PurchaseTargetUnits", row.purchaseTargetUnits());
            entry.putInt("MinimumPurchaseIntegrity",
                row.minimumPurchaseIntegrity());
            entry.putBoolean("Purchases", row.purchasesEnabled());
            entry.putBoolean("Sales", row.salesEnabled());
            list.add(entry);
        }
        return list;
    }

    private static List<PlayerWarehouseRow> readRows(ListTag list) {
        List<PlayerWarehouseRow> rows = new ArrayList<>();
        for (int index = 0; index < Math.min(list.size(), MAX_SYNCED_ROWS);
             index++) {
            CompoundTag entry = list.getCompound(index);
            rows.add(new PlayerWarehouseRow(entry.getString("CargoGood"),
                entry.getInt("Units"), entry.getInt("Capacity"),
                entry.getDouble("Integrity"), entry.getInt("PurchasePrice"),
                entry.getInt("SalePrice"), entry.getInt("SaleReserveUnits"),
                entry.getInt("PurchaseTargetUnits"),
                entry.getInt("MinimumPurchaseIntegrity"),
                entry.getBoolean("Purchases"), entry.getBoolean("Sales")));
        }
        return List.copyOf(rows);
    }
}
