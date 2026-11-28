package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeStationBinding;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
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
import net.minecraft.world.level.block.state.BlockState;

/** Bound auxiliary terminal for one player-operated trade point. */
public final class PlayerTradePointAuxiliaryBlockEntity
    extends PlayerTradePointAuxiliarySurfaceController
    implements PlayerTradePointBoundComponent {
    private static final int MAX_SYNCED_ROWS = 512;
    private static final float BEACON_ROTATION_DEGREES_PER_TICK = 1.5F;
    private UUID tradePointId;
    private UUID ownerId;
    private UUID placedBy;
    private String ownerName = "";
    private long uiRevision;
    private int page;
    private boolean saleMode;
    private String beaconBroadcastName = "";
    private BlockPos publishedBeaconPosition;
    private List<PlayerWarehouseRow> warehouseRows = List.of();
    public PlayerTradePointAuxiliaryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(), pos, state);
    }

    @Override public PlayerTradePointComponentType componentType() {
        if (getBlockState().getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            return PlayerTradePointComponentType.INFORMATION_CABINET;
        }
        return PlayerTradePointComponentType.BEACON;
    }

    @Override public UUID tradePointId() {
        return tradePointId;
    }

    @Override public UUID placedBy() { return placedBy; }

    @Override public void recordPlacement(UUID playerId) {
        if (placedBy == null) {
            placedBy = playerId;
            setChanged();
        }
    }

    @Override public UUID ownerId() { return ownerId; }

    public PlayerTradePointBlockEntity core() {
        if (!(level instanceof ServerLevel serverLevel)
            || !PlayerTradeFacilityAccess.isStatic(serverLevel, worldPosition)) return null;
        PlayerTradePointBlockEntity core = PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel, tradePointId);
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
        if (componentType() == PlayerTradePointComponentType.BEACON
            && beaconBroadcastName.isBlank()) {
            beaconBroadcastName = defaultBeaconName(next);
        }
        refreshWarehouse();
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

    public String markerName() {
        if (!beaconBroadcastName.isBlank()) return beaconBroadcastName;
        PlayerTradePointBlockEntity bound = core();
        return bound == null ? defaultBeaconName(null)
            : defaultBeaconName(bound);
    }

    public boolean beaconBroadcasting() {
        return tradePointId != null && PlayerTradeFacilityAccess.isStatic(level, worldPosition);
    }
    /** Last static publication address; retained through Sable assembly without coordinate projection. */
    public BlockPos publishedBeaconPosition() { return publishedBeaconPosition; }
    public void setPublishedBeaconPosition(BlockPos position) {
        if (java.util.Objects.equals(publishedBeaconPosition, position)) return;
        publishedBeaconPosition = position == null ? null : position.immutable();
        setChanged();
    }

    public float beaconRotorAngle(float partialTick) {
        return beaconBroadcasting() ? beaconRotorAngleAt(level.getGameTime(), partialTick) : 0.0F;
    }

    public static float beaconRotorAngleAt(long ticks, float partialTick) {
        long rotationTicks = (long) (360 / BEACON_ROTATION_DEGREES_PER_TICK);
        return (Math.floorMod(ticks, rotationTicks) + partialTick)
            * BEACON_ROTATION_DEGREES_PER_TICK;
    }

    public boolean calibrateCompass(ServerPlayer player, InteractionHand hand) {
        if (player.isSpectator() || !player.isAlive() || player.level() != level || isRemoved()
            || player.distanceToSqr(worldPosition.getCenter()) > 64
            || !isWorldUiStructureValid()
            || !PlayerTradeFacilityAccess.requireStatic(player, worldPosition)) return false;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.COMPASS)) return false;

        // Disable POI tracking so vanilla retains a target that is not a lodestone block.
        var tracker = new LodestoneTracker(Optional.of(GlobalPos.of(player.level().dimension(), worldPosition)), false);
        if (held.getCount() == 1) {
            held.set(DataComponents.LODESTONE_TRACKER, tracker);
        } else {
            ItemStack calibrated = held.copyWithCount(1);
            calibrated.set(DataComponents.LODESTONE_TRACKER, tracker);
            if (!player.hasInfiniteMaterials()) held.shrink(1);
            if (!player.getInventory().add(calibrated)) player.drop(calibrated, false);
        }
        player.playNotifySound(SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1);
        player.displayClientMessage(Component.translatable("message.cargoverse.player_trade_beacon.compass_bound"), true);
        return true;
    }

    public boolean openBeaconSettings(ServerPlayer player) {
        if (!PlayerTradeStationBinding.canAccessManagement(player, this)) return false;
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, viewer) ->
            new PlayerTradeBeaconMenu(id, inventory, this),
            Component.translatable("screen.cargoverse.player_trade_beacon.title")), buffer ->
                buffer.writeBlockPos(worldPosition).writeUtf(markerName(),
                    cn.or15.cargoverse.trademap.TradeMapMarkerNames.MAX_NAME_LENGTH));
        if (player.containerMenu instanceof PlayerTradeBeaconMenu menu) menu.broadcastChanges();
        return true;
    }

    public boolean updateBeaconBroadcastName(ServerPlayer player,
                                              String value) {
        PlayerTradePointBlockEntity bound = core();
        if (!PlayerTradeStationBinding.canAccessManagement(player, this)) return false;
        String normalized = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(value);
        if (normalized.isBlank()) normalized = defaultBeaconName(bound);
        if (normalized.equals(beaconBroadcastName)) return false;
        beaconBroadcastName = normalized;
        uiRevision++;
        markUpdated();
        PlayerTradePointBeaconSync.update(player.serverLevel(), this);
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
            PlayerTradePointBeaconSync.update(serverLevel, this);
        }
        if (componentType() == PlayerTradePointComponentType.INFORMATION_CABINET) refreshWarehouse();
    }

    public static void serverTick(net.minecraft.world.level.Level level,
                                  BlockPos pos, BlockState state,
                                  PlayerTradePointAuxiliaryBlockEntity terminal) {
        if (!PlayerTradeFacilityAccess.isStatic(level, pos)) return;
        if (level instanceof ServerLevel serverLevel
            && terminal.componentType() == PlayerTradePointComponentType.BEACON
            && terminal.beaconBroadcasting()
            && (level.getGameTime() + pos.asLong()) % 20L == 0L) {
            PlayerTradePointBeaconSync.update(serverLevel, terminal);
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
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (placedBy != null) tag.putUUID("PlacedBy", placedBy);
        tag.putString("OwnerName", ownerName);
        tag.putLong("UiRevision", uiRevision);
        tag.putInt("Page", page());
        tag.putBoolean("SaleMode", saleMode);
        tag.putString("BeaconBroadcastName", beaconBroadcastName);
        if (publishedBeaconPosition != null) tag.putLong("PublishedBeaconPosition", publishedBeaconPosition.asLong());
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : null;
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        placedBy = tag.hasUUID("PlacedBy") ? tag.getUUID("PlacedBy") : null;
        ownerName = tag.getString("OwnerName");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        page = Math.max(0, tag.getInt("Page"));
        saleMode = tag.getBoolean("SaleMode");
        beaconBroadcastName = cn.or15.cargoverse.trademap.TradeMapMarkerNames
            .normalizeName(tag.getString("BeaconBroadcastName"));
        publishedBeaconPosition = tag.contains("PublishedBeaconPosition", Tag.TAG_LONG)
            ? BlockPos.of(tag.getLong("PublishedBeaconPosition")) : null;
        if (tag.contains("WarehouseRows", Tag.TAG_LIST)) {
            warehouseRows = PlayerWarehouseRow.readRows(tag.getList("WarehouseRows",
                Tag.TAG_COMPOUND));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        super.saveAdditional(tag, registries);
        saveTerminalState(tag);
        tag.put("WarehouseRows", PlayerWarehouseRow.writeRows(warehouseRows));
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


}
