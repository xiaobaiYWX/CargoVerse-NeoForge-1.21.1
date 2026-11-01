package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerWarehouseType;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaController;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaFormationService;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaGeometry;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trade.PlayerWarehouseManagementService;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTransferSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;

/** Bound auxiliary terminal for one player-operated trade point. */
public final class PlayerTradePointAuxiliaryBlockEntity
    extends PlayerTradePointAuxiliarySurfaceController
    implements PlayerTradeAreaController, MenuProvider {
    private static final int MAX_SYNCED_ROWS = 512;
    private static final float BEACON_ROTATION_DEGREES_PER_TICK = 1.5F;
    private UUID tradePointId;
    private UUID ownerId;
    private UUID areaId;
    private BlockPos[] areaCorners = new BlockPos[0];
    private String ownerName = "";
    private long uiRevision;
    private int page;
    private boolean saleMode;
    private String beaconBroadcastName = "";
    private boolean beaconBroadcasting = true;
    private BlockPos publishedBeaconPosition;
    private float beaconRotorPausedAngle;
    private long beaconRotorStartedAt;
    private List<PlayerWarehouseRow> warehouseRows = List.of();
    private boolean warehouseUnloading;
    private PlayerWarehouseType warehouseType = PlayerWarehouseType.SOLID;
    private int warehouseCargoIndex;
    private int warehouseRequestedUnits = 1;
    private PlayerWarehouseTransferSnapshot warehouseTransfer =
        PlayerWarehouseTransferSnapshot.EMPTY;

    public PlayerTradePointAuxiliaryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(), pos, state);
    }

    @Override public PlayerTradePointComponentType componentType() {
        if (getBlockState().getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            return PlayerTradePointComponentType.INFORMATION_CABINET;
        }
        if (getBlockState().getBlock() instanceof PlayerWarehouseTerminalBlock)
            return PlayerTradePointComponentType.INVENTORY_TERMINAL;
        return PlayerTradePointComponentType.BEACON;
    }

    @Override public UUID tradePointId() {
        return tradePointId;
    }

    @Override public UUID ownerId() { return ownerId; }

    @Override public PlayerTradeAreaType areaType() { return PlayerTradeAreaType.MANAGEMENT; }
    @Override public cn.or15.cargoverse.locator.CargoLocatorType locatorType() {
        return warehouseUnloading ? cn.or15.cargoverse.locator.CargoLocatorType.UNLOADING
            : cn.or15.cargoverse.locator.CargoLocatorType.LOADING;
    }
    @Override public BlockPos markerGroundPosition() {
        return isWarehouseTerminal() ? PlayerWarehouseTerminalBlock.Part.BOTTOM_BACK_RIGHT.position(worldPosition,
            getBlockState().getValue(PlayerWarehouseTerminalBlock.FACING)) : worldPosition;
    }
    @Override public UUID areaId() { return areaId; }
    @Override public BlockPos[] areaCorners() { return areaCorners.clone(); }
    @Override public boolean isAreaFormed() { return isWarehouseTerminal() && areaId != null && areaCorners.length == 4; }
    @Override public void formArea(UUID id, BlockPos[] corners) {
        if (!isWarehouseTerminal()) return;
        areaId = id;
        areaCorners = java.util.Arrays.stream(corners).map(BlockPos::immutable).toArray(BlockPos[]::new);
        if (level instanceof ServerLevel server && tradePointId != null) PlayerTradeAreaSavedData.get(server).bind(id, tradePointId);
        uiRevision++; markUpdated();
    }
    @Override public void clearArea(UUID expected) {
        if (expected != null && !expected.equals(areaId)) return;
        areaId = null; areaCorners = new BlockPos[0]; uiRevision++; markUpdated();
    }
    @Override public net.minecraft.world.phys.AABB areaBounds() {
        return isAreaFormed() ? PlayerTradeAreaGeometry.bounds(areaCorners) : new net.minecraft.world.phys.AABB(worldPosition);
    }
    public PlayerTradePointAuxiliaryBlockEntity operationArea() {
        return isWarehouseTerminal() && isAreaUsable() && core() != null ? this : null;
    }

    public PlayerTradePointBlockEntity core() {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return null;
        PlayerTradePointBlockEntity core = level instanceof ServerLevel serverLevel
            ? PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel,
                tradePointId) : null;
        return core != null && core.isBoundComponent(componentType(),
            worldPosition) ? core : null;
    }

    public boolean bindTo(PlayerTradePointBlockEntity next) {
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)
            || next == null || !next.isAvailable()) return false;
        if (tradePointId != null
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
        if (isAreaFormed()) PlayerTradeAreaSavedData.get(serverLevel).bind(areaId, tradePointId);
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
        unbindArea();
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
        unbindArea();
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

    private void unbindArea() {
        if (isAreaFormed() && level instanceof ServerLevel server)
            PlayerTradeAreaSavedData.get(server).unbind(areaId, tradePointId);
    }

    private void refreshBeaconMarker() {
        if (level instanceof ServerLevel serverLevel
            && componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.update(serverLevel, this);
        }
    }

    private boolean requireBeaconAccess(ServerPlayer player) {
        if (!PlayerTradeFacilityAccess.requireStatic(player, worldPosition)) return false;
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
    /** Last static publication address; retained through Sable assembly without coordinate projection. */
    public BlockPos publishedBeaconPosition() { return publishedBeaconPosition; }
    public void setPublishedBeaconPosition(BlockPos position) {
        if (java.util.Objects.equals(publishedBeaconPosition, position)) return;
        publishedBeaconPosition = position == null ? null : position.immutable();
        setChanged();
    }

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
        if (player.isSpectator() || !isWorldUiStructureValid()
            || isRemoved() || player.level().getBlockEntity(worldPosition) != this
            || player.distanceToSqr(worldPosition.getCenter()) > 64) return false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, viewer) ->
            new PlayerTradeBeaconMenu(id, inventory, this),
            Component.translatable("screen.cargoverse.player_trade_beacon.title")), buffer ->
                buffer.writeBlockPos(worldPosition).writeUtf(markerName(),
                    cn.or15.cargoverse.trademap.TradeMapMarkerNames.MAX_NAME_LENGTH));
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
        if (!PlayerTradeFacilityAccess.isStatic(level, worldPosition)) {
            if (componentType() == PlayerTradePointComponentType.BEACON) {
                PlayerTradePointBeaconSync.suspend(serverLevel, this);
            }
            return;
        }
        if (isAreaFormed() && PlayerTradeAreaSavedData.get(serverLevel).entry(areaId) == null) clearArea(areaId);
        if (tradePointId != null && !PlayerTradePointSavedData.get(serverLevel).contains(tradePointId)) {
            // The core was removed while this component's chunk was unloaded.
            clearBindingFromCore(tradePointId);
            return;
        }
        cn.or15.cargoverse.playertrade.PlayerTradeLogisticsNetwork.get(serverLevel).reconcile(serverLevel, this);
        if (tradePointId != null && ownerId == null) {
            ownerId = PlayerTradePointSavedData.get(serverLevel).ownerOf(
                tradePointId);
        }
        if (componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.register(serverLevel, this);
        }
        if (componentType() == PlayerTradePointComponentType.INFORMATION_CABINET) refreshWarehouse();
    }

    public static void serverTick(net.minecraft.world.level.Level level,
                                  BlockPos pos, BlockState state,
                                  PlayerTradePointAuxiliaryBlockEntity terminal) {
        if (!PlayerTradeFacilityAccess.isStatic(level, pos)) return;
        if (level instanceof ServerLevel serverLevel
            && terminal.componentType() == PlayerTradePointComponentType.BEACON
            && (level.getGameTime() + pos.asLong()) % 20L == 0L) {
            PlayerTradePointBeaconSync.register(serverLevel, terminal);
            return;
        }
        if (level instanceof ServerLevel && terminal.isWarehouseTerminal()
            && (level.getGameTime() + pos.asLong()) % 10L == 0L) {
            PlayerTradeAreaFormationService.reconcile(terminal);
            terminal.refreshWarehouseTransfer();
            return;
        }
        if (!(level instanceof ServerLevel)
            || terminal.componentType() != PlayerTradePointComponentType.INFORMATION_CABINET
            || (level.getGameTime() + pos.asLong()) % 20L != 0L) return;
        terminal.refreshWarehouse();
    }

    public long uiRevision() { return uiRevision; }
    public int page() { return PlayerWarehousePaging.clampPage(page,
        visibleWarehouseRows().size()); }
    public boolean saleMode() { return saleMode; }
    public List<PlayerWarehouseRow> warehouseRows() { return warehouseRows; }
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

    private List<PlayerWarehouseRow> visibleWarehouseRows() {
        return warehouseRows.stream().filter(row -> saleMode
            ? row.salesEnabled() : row.purchasesEnabled()).toList();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveTerminalState(tag);
    }

    private void saveTerminalState(CompoundTag tag) {
        if (isAreaFormed()) {
            tag.putUUID("AreaId", areaId);
            tag.putLongArray("AreaCorners", java.util.Arrays.stream(areaCorners).mapToLong(BlockPos::asLong).toArray());
        }
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        tag.putString("OwnerName", ownerName);
        tag.putLong("UiRevision", uiRevision);
        tag.putInt("Page", page());
        tag.putBoolean("SaleMode", saleMode);
        tag.putBoolean("WarehouseUnloading", warehouseUnloading);
        tag.putString("WarehouseType", warehouseType.id());
        tag.putInt("WarehouseCargoIndex", warehouseCargoIndex);
        tag.putInt("WarehouseRequestedUnits", warehouseRequestedUnits);
        tag.putString("BeaconBroadcastName", beaconBroadcastName);
        tag.putBoolean("BeaconBroadcasting", beaconBroadcasting);
        if (publishedBeaconPosition != null) tag.putLong("PublishedBeaconPosition", publishedBeaconPosition.asLong());
        tag.putFloat("BeaconRotorPausedAngle", beaconRotorPausedAngle);
        tag.putLong("BeaconRotorStartedAt", beaconRotorStartedAt);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        long[] corners = tag.getLongArray("AreaCorners");
        areaId = isWarehouseTerminal() && tag.hasUUID("AreaId") && corners.length == 4 ? tag.getUUID("AreaId") : null;
        areaCorners = areaId == null ? new BlockPos[0] : java.util.Arrays.stream(corners).mapToObj(BlockPos::of).toArray(BlockPos[]::new);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        ownerName = tag.getString("OwnerName");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        page = Math.max(0, tag.getInt("Page"));
        saleMode = tag.getBoolean("SaleMode");
        warehouseUnloading = tag.getBoolean("WarehouseUnloading");
        warehouseType = PlayerWarehouseType.fromSaved(tag.getString("WarehouseType"));
        warehouseCargoIndex = Math.max(0, tag.getInt("WarehouseCargoIndex"));
        warehouseRequestedUnits = Math.clamp(tag.getInt("WarehouseRequestedUnits"), 1, 100);
        warehouseTransfer = PlayerWarehouseTransferSnapshot.read(tag.getCompound("WarehouseTransfer"));
        beaconBroadcastName = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(tag.getString("BeaconBroadcastName"));
        beaconBroadcasting = !tag.contains("BeaconBroadcasting")
            || tag.getBoolean("BeaconBroadcasting");
        publishedBeaconPosition = tag.contains("PublishedBeaconPosition", Tag.TAG_LONG)
            ? BlockPos.of(tag.getLong("PublishedBeaconPosition")) : null;
        beaconRotorPausedAngle = normalizeAngle(
            tag.getFloat("BeaconRotorPausedAngle"));
        beaconRotorStartedAt = Math.max(0L,
            tag.getLong("BeaconRotorStartedAt"));
        if (tag.contains("WarehouseRows", Tag.TAG_LIST)) {
            warehouseRows = PlayerWarehouseRow.readRows(tag.getList("WarehouseRows",
                Tag.TAG_COMPOUND));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        super.saveAdditional(tag, registries);
        saveTerminalState(tag);
        if (isWarehouseTerminal()) tag.put("WarehouseTransfer", warehouseTransfer.write());
        else tag.put("WarehouseRows", PlayerWarehouseRow.writeRows(warehouseRows));
        return tag;
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void refreshWarehouse() {
        if (!(level instanceof ServerLevel)
            || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        PlayerTradePointBlockEntity bound = core();
        List<PlayerWarehouseRow> next = new ArrayList<>();
        if (bound != null) {
            for(var listing:bound.listingSnapshot()) {
                next.add(PlayerWarehouseRow.fromListing(listing));
                if(next.size()>=MAX_SYNCED_ROWS) break;
            }
            for (var row : bound.fluidWarehouseRows()) {
                if (next.size() >= MAX_SYNCED_ROWS) break;
                next.add(row);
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


    public boolean isWarehouseTerminal() {
        return componentType() == PlayerTradePointComponentType.INVENTORY_TERMINAL;
    }
    public boolean requireWarehouseAccess(ServerPlayer player) {
        if (player == null || player.level() != level || !isWarehouseTerminal() || !isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition)
            || player.distanceToSqr(worldPosition.getCenter()) > 64.0D) return false;
        var bound = core();
        return bound != null && bound.requireManagementAccess(player);
    }
    public boolean warehouseUnloading() { return warehouseUnloading; }
    public PlayerWarehouseType warehouseType() { return warehouseType; }
    public boolean selectWarehouse(ServerPlayer player, PlayerWarehouseType type) {
        if (type == null || !requireWarehouseAccess(player) || !core().isOwner(player)) return false;
        if (warehouseType == type) return true;
        warehouseType = type;
        warehouseCargoIndex = 0;
        refreshWarehouseTransfer();
        uiRevision++;
        markUpdated();
        return true;
    }
    public int warehouseCargoIndex() { return warehouseCargoIndex; }
    public double warehouseRequestedUnits() { return warehouseRequestedUnits; }
    public PlayerWarehouseTransferSnapshot warehouseTransfer() { return warehouseTransfer; }

    public boolean changeWarehouseCargo(ServerPlayer player, int delta) {
        if (!requireWarehouseAccess(player) || delta == 0 || !(level instanceof ServerLevel server)) return false;
        if (warehouseType.cargoKind().isFluid()) {
            var area=operationArea();
            var asset=area==null?null:cn.or15.cargoverse.trade.CargoTerminalDetectionService.detect(server,area.areaBounds());
            int count=cn.or15.cargoverse.trade.FluidCargoService.select(server,core(),"",asset,warehouseUnloading,warehouseCargoIndex,true).count();
            if (count <= 1) return false;
            warehouseCargoIndex = Math.floorMod(warehouseCargoIndex + Integer.signum(delta), count);
            refreshWarehouseTransfer(); markUpdated(); return true;
        }
        if (warehouseType == PlayerWarehouseType.LIVING) {
            int count=core().livingWarehouseRows().size();
            if(count<=1) return false;
            warehouseCargoIndex=Math.floorMod(warehouseCargoIndex+Integer.signum(delta),count);
            refreshWarehouseTransfer(); markUpdated(); return true;
        }
        if (warehouseType != PlayerWarehouseType.SOLID) return false;
        var selection = PlayerWarehouseManagementService.select(server, this, warehouseUnloading, warehouseCargoIndex);
        if (selection.count() <= 1) return false;
        warehouseCargoIndex = Math.floorMod(selection.index() + Integer.signum(delta), selection.count());
        refreshWarehouseTransfer(); markUpdated(); return true;
    }
    public boolean toggleWarehouseMode(ServerPlayer player) {
        if ((warehouseType != PlayerWarehouseType.SOLID && !warehouseType.cargoKind().isFluid()) || !requireWarehouseAccess(player)) return false;
        warehouseUnloading = !warehouseUnloading; warehouseCargoIndex = 0;
        refreshWarehouseTransfer(); markUpdated(); return true;
    }
    public boolean setWarehouseRequestedUnits(ServerPlayer player, double value) {
        if ((warehouseType != PlayerWarehouseType.SOLID && !warehouseType.cargoKind().isFluid()) || !requireWarehouseAccess(player) || !Double.isFinite(value)) return false;
        if (warehouseType.cargoKind().isFluid() && !core().fluidWarehouseAvailable()) return false;
        warehouseRequestedUnits = (int) PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.quantize(value);
        refreshWarehouseTransfer(); markUpdated(); return true;
    }
    public boolean executeWarehouseTransfer(ServerPlayer player, boolean unloading) {
        if (warehouseUnloading != unloading) return false;
        boolean success = PlayerWarehouseManagementService.execute(player, this);
        refreshWarehouseTransfer();
        return success;
    }
    public boolean openSettings(ServerPlayer player) {
        if (!requireWarehouseAccess(player)) return false;
        var bound = core();
        if (bound == null || !bound.requireAvailable(player)) return false;
        if (!bound.isOwner(player)) {
            player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        bound.refreshVaultStock();
        player.openMenu(this, worldPosition);
        return true;
    }
    @Override public Component getDisplayName() {
        return Component.translatable("screen.cargoverse.player_trade_inventory.title");
    }
    @Override public AbstractContainerMenu createMenu(int id,
        Inventory inventory, Player player) {
        var bound = core();
        return isWarehouseTerminal() && isWorldUiStructureValid() && bound != null && bound.isOwner(player)
            ? new PlayerTradeInventoryMenu(id, inventory, this) : null;
    }
    private void refreshWarehouseTransfer() {
        if (!isWarehouseTerminal() || !(level instanceof ServerLevel server)
            || !PlayerTradeFacilityAccess.isStatic(level, worldPosition)) return;
        var next = warehouseType == PlayerWarehouseType.SOLID
            ? PlayerWarehouseManagementService.preview(server, this, warehouseUnloading, warehouseCargoIndex, warehouseRequestedUnits)
            : warehouseType.cargoKind().isFluid() ? cn.or15.cargoverse.trade.FluidCargoService.warehousePreview(server,this,warehouseUnloading,warehouseCargoIndex,warehouseRequestedUnits)
            : warehouseType == PlayerWarehouseType.LIVING ? livingWarehousePreview()
            : new PlayerWarehouseTransferSnapshot("", "", "", 0, 0, 0, 0, 0, 0,
                warehouseRequestedUnits, warehouseUnloading, false, false, "warehouse_disconnected");
        warehouseCargoIndex = next.selectionIndex();
        if (next.equals(warehouseTransfer)) return;
        warehouseTransfer = next; uiRevision++; markUpdated();
    }
    private PlayerWarehouseTransferSnapshot livingWarehousePreview() {
        var bound=core();
        var rows=bound==null?List.<PlayerWarehouseRow>of():bound.livingWarehouseRows();
        if(rows.isEmpty()) return new PlayerWarehouseTransferSnapshot("","","",0,0,0,0,0,0,warehouseRequestedUnits,
            false,false,false,bound!=null && bound.livingWarehouseAvailable()?"living_recognition_only":"warehouse_disconnected",1);
        int index=Math.floorMod(warehouseCargoIndex,rows.size()); var row=rows.get(index);
        return new PlayerWarehouseTransferSnapshot("",row.cargoGoodId(),row.displayName(),index,rows.size(),row.units(),row.units(),
            0,0,warehouseRequestedUnits,false,false,false,"living_recognition_only",1);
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

}
