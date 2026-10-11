package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import cn.or15.cargoverse.network.OpenPlayerTradeBeaconSettingsPacket;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeGoodCatalog;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import java.util.ArrayList;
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

/** Bound inventory-management terminal or trade-map beacon. */
public final class PlayerTradePointAuxiliaryBlockEntity
    extends PlayerTradePointAuxiliarySurfaceController
    implements MenuProvider, PlayerTradePointBoundComponent {
    private static final int MAX_SYNCED_ROWS = 128;
    private static final float BEACON_ROTATION_DEGREES_PER_TICK = 1.5F;
    private UUID tradePointId;
    private String ownerName = "";
    private long uiRevision;
    private int page;
    private boolean saleMode;
    private String beaconBroadcastName = "";
    private boolean beaconBroadcasting = true;
    private float beaconRotorPausedAngle;
    private long beaconRotorStartedAt;
    private List<PlayerWarehouseRow> warehouseRows = List.of();

    public PlayerTradePointAuxiliaryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(), pos, state);
    }

    @Override public PlayerTradePointComponentType componentType() {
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

    public PlayerTradePointBlockEntity core() {
        PlayerTradePointBlockEntity core = level instanceof ServerLevel serverLevel
            ? PlayerTradePointSavedData.get(serverLevel).resolve(serverLevel,
                tradePointId) : null;
        return core != null && core.isBoundComponent(componentType(),
            worldPosition) ? core : null;
    }

    public boolean bindNearest(Player player) {
        if (!(level instanceof ServerLevel serverLevel) || player == null) {
            return false;
        }
        PlayerTradePointBlockEntity next = PlayerTradePointSavedData.get(
            serverLevel).nearest(serverLevel, worldPosition, player.getUUID(),
                64.0D);
        if (next == null) return false;
        PlayerTradePointBlockEntity previous = core();
        if (previous != null && previous != next) {
            previous.unbindComponent(componentType(), worldPosition);
        }
        if (componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.remove(serverLevel, worldPosition);
        }
        tradePointId = next.tradePointId();
        ownerName = player.getScoreboardName();
        if (componentType() == PlayerTradePointComponentType.BEACON
            && beaconBroadcastName.isBlank()) {
            beaconBroadcastName = defaultBeaconName(next);
        }
        next.bindComponent(componentType(), worldPosition);
        refreshWarehouse();
        markUpdated();
        if (componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.update(serverLevel, this);
        }
        return true;
    }

    public void unbind() {
        if (level instanceof ServerLevel serverLevel
            && componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.remove(serverLevel, worldPosition);
        }
        PlayerTradePointBlockEntity bound = core();
        if (bound != null) {
            bound.unbindComponent(componentType(), worldPosition);
        }
        tradePointId = null;
        warehouseRows = List.of();
        page = 0;
        uiRevision++;
        markUpdated();
    }

    public void clearBindingFromCore(UUID coreId) {
        if (coreId == null || !coreId.equals(tradePointId)) return;
        if (level instanceof ServerLevel serverLevel
            && componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.remove(serverLevel, worldPosition);
        }
        tradePointId = null;
        warehouseRows = List.of();
        page = 0;
        uiRevision++;
        markUpdated();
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
        PlayerTradePointBlockEntity bound = core();
        if (componentType() != PlayerTradePointComponentType.BEACON
            || bound == null || !bound.isOwner(player)) return false;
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
        PlayerTradePointBlockEntity bound = core();
        if (componentType() != PlayerTradePointComponentType.BEACON
            || bound == null || !bound.isOwner(player)) return false;
        PacketDistributor.sendToPlayer(player,
            new OpenPlayerTradeBeaconSettingsPacket(worldPosition,
                markerName()));
        return true;
    }

    public boolean updateBeaconBroadcastName(ServerPlayer player,
                                              String value) {
        PlayerTradePointBlockEntity bound = core();
        if (componentType() != PlayerTradePointComponentType.BEACON
            || bound == null || !bound.isOwner(player)) return false;
        String normalized = cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity
            .normalizeName(value);
        if (normalized.isBlank()) normalized = defaultBeaconName(bound);
        if (normalized.equals(beaconBroadcastName)) return false;
        beaconBroadcastName = normalized;
        uiRevision++;
        markUpdated();
        PlayerTradePointBeaconSync.setBroadcasting(player.serverLevel(), this);
        return true;
    }

    public UUID markerOwner() {
        PlayerTradePointBlockEntity bound = core();
        return bound == null ? new UUID(0L, 0L) : bound.ownerId();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel serverLevel)
            || tradePointId == null) return;
        if (!PlayerTradePointSavedData.get(serverLevel).contains(tradePointId)) {
            // The core was removed while this component's chunk was unloaded.
            clearBindingFromCore(tradePointId);
            return;
        }
        if (core() != null
            && componentType() == PlayerTradePointComponentType.BEACON) {
            PlayerTradePointBeaconSync.register(serverLevel, this);
        }
    }

    @Override public Component getDisplayName() {
        return Component.translatable(componentType()
            == PlayerTradePointComponentType.INVENTORY_TERMINAL
            ? "screen.cargoverse.player_trade_inventory.title"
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
        if (!(level instanceof ServerLevel)
            || terminal.componentType()
                != PlayerTradePointComponentType.INVENTORY_TERMINAL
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

    public boolean openSettings(net.minecraft.server.level.ServerPlayer player) {
        PlayerTradePointBlockEntity bound = core();
        if (bound == null || !bound.isOwner(player)) return false;
        player.openMenu(this, worldPosition);
        return true;
    }

    private List<PlayerWarehouseRow> visibleWarehouseRows() {
        return warehouseRows.stream().filter(row -> saleMode
            ? row.salesEnabled() : row.purchasesEnabled()).toList();
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (tradePointId != null) tag.putUUID("TradePointId", tradePointId);
        tag.putString("OwnerName", ownerName);
        tag.putLong("UiRevision", uiRevision);
        tag.putInt("Page", page());
        tag.putBoolean("SaleMode", saleMode);
        tag.putString("BeaconBroadcastName", beaconBroadcastName);
        tag.putBoolean("BeaconBroadcasting", beaconBroadcasting);
        tag.putFloat("BeaconRotorPausedAngle", beaconRotorPausedAngle);
        tag.putLong("BeaconRotorStartedAt", beaconRotorStartedAt);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : null;
        ownerName = tag.getString("OwnerName");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        page = Math.max(0, tag.getInt("Page"));
        saleMode = tag.getBoolean("SaleMode");
        beaconBroadcastName = cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity
            .normalizeName(tag.getString("BeaconBroadcastName"));
        beaconBroadcasting = !tag.contains("BeaconBroadcasting")
            || tag.getBoolean("BeaconBroadcasting");
        beaconRotorPausedAngle = normalizeAngle(
            tag.getFloat("BeaconRotorPausedAngle"));
        beaconRotorStartedAt = Math.max(0L,
            tag.getLong("BeaconRotorStartedAt"));
        if (tag.contains("WarehouseRows", Tag.TAG_LIST)) {
            warehouseRows = readRows(tag.getList("WarehouseRows",
                Tag.TAG_COMPOUND));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        tag.put("WarehouseRows", writeRows(warehouseRows));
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
                next.add(new PlayerWarehouseRow(listing.cargoGoodId(),
                    listing.units(), listing.capacity(),
                    listing.averageIntegrity(), listing.purchasesEnabled(),
                    listing.salesEnabled()));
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

    private void markUpdated() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private String defaultBeaconName(PlayerTradePointBlockEntity bound) {
        if (bound != null && !bound.tradePointDisplayName().isBlank()) {
            return bound.tradePointDisplayName();
        }
        return ownerName.isBlank() ? "Player Trade Point"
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
                entry.getDouble("Integrity"), entry.getBoolean("Purchases"),
                entry.getBoolean("Sales")));
        }
        return List.copyOf(rows);
    }
}
