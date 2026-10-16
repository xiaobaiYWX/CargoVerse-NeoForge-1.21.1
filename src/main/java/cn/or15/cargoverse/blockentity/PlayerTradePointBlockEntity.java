package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.playertrade.PlayerTradePermissionService;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaSavedData;
import cn.or15.cargoverse.playertrade.PlayerTradeWarehouseInventory;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync;
import cn.or15.cargoverse.worldui.WorldUiController;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.EnumMap;
import java.util.Map;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Runtime authority for one player-operated trade point. */
public final class PlayerTradePointBlockEntity extends PlayerTradePointSurfaceController
{
    private UUID tradePointId = UUID.randomUUID();
    private UUID ownerId = new UUID(0L, 0L);
    private String ownerDisplayName = "";
    private String tradePointDisplayName = "";
    private boolean open;
    private int cachedReadinessMask;
    private long totalCargoThroughput;
    private long totalTradeValue;
    private long netProfit;
    private long uiRevision;
    private ItemStack settlementUnit = ItemStack.EMPTY;
    private final Map<PlayerTradePointComponentType, BlockPos> components =
        new EnumMap<>(PlayerTradePointComponentType.class);
    /** Old-save inventory waiting to move into the bound warehouse terminal. */
    private final PlayerTradeWarehouseInventory legacyWarehouse =
        new PlayerTradeWarehouseInventory();
    private final Map<UUID, PlayerTradeManager> managers =
        new LinkedHashMap<>();

    public PlayerTradePointBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT.get(), pos, state);
    }

    public UUID tradePointId() { return tradePointId; }
    public UUID ownerId() { return ownerId; }
    public String ownerDisplayName() { return ownerDisplayName; }
    public String tradePointDisplayName() { return tradePointDisplayName; }
    @Override public long uiRevision() { return uiRevision; }
    public long totalCargoThroughput() { return totalCargoThroughput; }
    public long totalTradeValue() { return totalTradeValue; }
    public long netProfit() { return netProfit; }
    public boolean isOwner(Player player) {
        return player != null && ownerId.equals(player.getUUID());
    }
    /** Management terminals accept the owner and explicitly delegated players. */
    public boolean canManage(Player player) {
        return player != null && (isOwner(player)
            || managers.containsKey(player.getUUID()));
    }
    public boolean requireManagementAccess(ServerPlayer player) {
        if (canManage(player)) return true;
        if (player != null) player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.manager_only"), true);
        return false;
    }
    public List<PlayerTradeManager> managerSnapshot() {
        return List.copyOf(managers.values());
    }
    public boolean addManager(UUID playerId, String playerName) {
        if (playerId == null || playerId.equals(ownerId)
            || managers.size() >= 64 && !managers.containsKey(playerId)) {
            return false;
        }
        PlayerTradeManager manager = new PlayerTradeManager(playerId,
            playerName);
        if (manager.equals(managers.get(playerId))) return true;
        managers.put(playerId, manager);
        markUpdated();
        return true;
    }
    public boolean removeManager(UUID playerId) {
        if (playerId == null || managers.remove(playerId) == null) return false;
        markUpdated();
        return true;
    }
    public boolean isOpen() { return open; }
    public boolean isOperational() {
        if (!open || !hasRequiredComponents(readinessMask())) return false;
        return !(level instanceof ServerLevel)
            || warehouseTerminal() != null && migrateLegacyWarehouse();
    }
    public boolean hasStock() {
        PlayerTradePointAuxiliaryBlockEntity warehouse = warehouseTerminal();
        return warehouse != null ? warehouse.hasWarehouseStock()
            : legacyWarehouse.hasStock();
    }
    public boolean handlesCargo() {
        return isOperational() && listingSnapshot().stream().anyMatch(value ->
            value.purchasesEnabled() || value.salesEnabled());
    }
    public boolean componentReady(PlayerTradePointComponentType type) {
        return (readinessMask() & componentBit(type)) != 0;
    }
    public void setOwner(UUID owner) {
        setOwner(owner, "");
    }
    public void setOwner(UUID owner, String displayName) {
        if (owner == null) return;
        String normalizedName = normalizeName(displayName);
        if (owner.equals(ownerId) && normalizedName.equals(ownerDisplayName)) return;
        ownerId = owner;
        ownerDisplayName = normalizedName;
        managers.remove(owner);
        register();
        markUpdated();
    }
    public void setTradePointDisplayName(String displayName) {
        String normalized = normalizeName(displayName);
        if (normalized.equals(tradePointDisplayName)) return;
        tradePointDisplayName = normalized;
        markUpdated();
    }
    public boolean enableTrading() {
        if (open) return true;
        if (!hasRequiredComponents(readinessMask())) return false;
        open = true;
        markUpdated();
        return true;
    }

    public boolean pauseTrading() {
        if (!open) return true;
        open = false;
        markUpdated();
        return true;
    }

    @Override public boolean enableFromWorldUi(ServerPlayer player) {
        if (!isOwner(player)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        boolean changed = enableTrading();
        if (!changed) player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.incomplete"), true);
        return changed;
    }

    @Override public boolean pauseFromWorldUi(ServerPlayer player) {
        if (!isOwner(player)) {
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.player_trade_point.owner_only"), true);
            return false;
        }
        return pauseTrading();
    }

    @Override public boolean openPermissionsFromWorldUi(ServerPlayer player) {
        return PlayerTradePermissionService.open(player, this);
    }

    public void recordTrade(long value, long profitDelta, int cargoUnits) {
        if (value <= 0L && profitDelta == 0L && cargoUnits <= 0) return;
        totalCargoThroughput = saturatingAdd(totalCargoThroughput,
            Math.max(0, cargoUnits));
        totalTradeValue = saturatingAdd(totalTradeValue, Math.max(0L, value));
        netProfit = saturatingAdd(netProfit, profitDelta);
        markUpdated();
    }

    public boolean bindComponent(PlayerTradePointComponentType type,
                                 BlockPos pos) {
        if (type == null || pos == null) return false;
        BlockPos previous = components.get(type);
        if (previous != null) return previous.equals(pos);
        components.put(type, pos.immutable());
        if (type.required()) open = false;
        markUpdated();
        return true;
    }

    public void unbindComponent(PlayerTradePointComponentType type,
                                BlockPos pos) {
        if (type == null || pos == null || !pos.equals(components.get(type))) {
            return;
        }
        components.remove(type);
        if (type.required()) open = false;
        markUpdated();
    }

    public boolean isBoundComponent(PlayerTradePointComponentType type,
                                    BlockPos pos) {
        return type != null && pos != null && pos.equals(components.get(type));
    }

    /** Returns the registered controller position for a bound component. */
    public BlockPos componentPosition(PlayerTradePointComponentType type) {
        BlockPos pos = type == null ? null : components.get(type);
        return pos == null ? null : pos.immutable();
    }

    public Map<PlayerTradePointComponentType, BlockPos> componentPositions() {
        return Map.copyOf(components);
    }

    public void unbindAllComponents() {
        boolean changed = open || !components.isEmpty();
        open = false;
        if (level instanceof ServerLevel serverLevel) {
            // Area membership is persistent even when one or more marker
            // chunks are not currently loaded.
            PlayerTradeAreaSavedData.get(serverLevel).unbindByCore(tradePointId);
        }
        Map.copyOf(components).forEach(this::clearComponentBinding);
        components.clear();
        if (changed) markUpdated();
    }

    /** Resolves the collectively bound four-marker operation area. */
    public PlayerTradeAreaMarkerBlockEntity operationArea(
        PlayerTradeAreaType type) {
        if (type == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        BlockPos pos = components.get(type.componentType());
        if (pos == null || !serverLevel.getChunkSource().hasChunk(
            pos.getX() >> 4, pos.getZ() >> 4)) return null;
        return serverLevel.getBlockEntity(pos)
            instanceof PlayerTradeAreaMarkerBlockEntity marker
            && marker.areaType() == type
            && tradePointId.equals(marker.tradePointId())
            && marker.isFormed() ? marker : null;
    }

    public int readinessMask() {
        int mask = settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            ? walletReadinessBit() : 0;
        if (!(level instanceof ServerLevel serverLevel)) {
            return cachedReadinessMask;
        }
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            BlockPos pos = components.get(type);
            if (pos == null) continue;
            if (!serverLevel.getChunkSource().hasChunk(pos.getX() >> 4,
                pos.getZ() >> 4)) {
                // A bound component remains valid while its chunk is unloaded.
                // Destruction/replacement invalidates it when that chunk is live.
                mask |= componentBit(type);
                continue;
            }
            if (hasComponentController(serverLevel, type, pos)) {
                mask |= componentBit(type);
            }
        }
        cachedReadinessMask = mask;
        return mask;
    }

    public static int componentBit(PlayerTradePointComponentType type) {
        return 1 << type.ordinal();
    }

    public static int walletReadinessBit() {
        return 1 << PlayerTradePointComponentType.values().length;
    }

    public static int requiredReadinessMask() {
        int mask = walletReadinessBit();
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            if (type.required()) mask |= componentBit(type);
        }
        return mask;
    }

    public static boolean hasRequiredComponents(int mask) {
        int required = requiredReadinessMask();
        return (mask & required) == required;
    }

    public static void serverTick(ServerLevel level, BlockPos pos,
                                  BlockState state,
                                  PlayerTradePointBlockEntity core) {
        if (level.getGameTime() % 20L != 0L) return;
        core.removeMissingComponentControllers(level);
        core.migrateLegacyWarehouse();
        int previousMask = core.cachedReadinessMask;
        int currentMask = core.readinessMask();
        if (core.open && !hasRequiredComponents(currentMask)) {
            core.open = false;
            core.markUpdated();
        } else if (previousMask != currentMask) {
            core.markUpdated();
        }
    }

    private boolean hasComponentController(ServerLevel level,
        PlayerTradePointComponentType type, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return entity instanceof PlayerTradePointBoundComponent component
            && type == component.componentType()
            && tradePointId.equals(component.tradePointId())
            && (!(entity instanceof WorldUiController ui)
                || ui.isWorldUiStructureValid())
            && (!(entity instanceof PlayerTradeAreaMarkerBlockEntity area)
                || area.isFormed() && area.isController());
    }

    /** Repairs stale bindings after external edits that skipped removal callbacks. */
    private void removeMissingComponentControllers(ServerLevel level) {
        for (var entry : Map.copyOf(components).entrySet()) {
            BlockPos pos = entry.getValue();
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                || hasComponentController(level, entry.getKey(), pos)) continue;
            if (entry.getKey() == PlayerTradePointComponentType.INVENTORY_TERMINAL
                && level.getBlockEntity(pos)
                    instanceof PlayerTradePointAuxiliaryBlockEntity warehouse
                && warehouse.componentType()
                    == PlayerTradePointComponentType.INVENTORY_TERMINAL
                && tradePointId.equals(warehouse.tradePointId())) {
                warehouse.onWarehouseTerminalRemoved();
                continue;
            }
            unbindComponent(entry.getKey(), pos);
            if (entry.getKey() == PlayerTradePointComponentType.INVENTORY_TERMINAL) {
                onWarehouseInventoryDestroyed();
            }
        }
    }

    public PlayerTradeListing listing(String goodId) {
        PlayerTradePointAuxiliaryBlockEntity warehouse = warehouseTerminal();
        if (warehouse != null && migrateLegacyWarehouse()) {
            return warehouse.warehouseListing(goodId);
        }
        return legacyWarehouse.listing(goodId);
    }

    public List<PlayerTradeListing> listingSnapshot() {
        PlayerTradePointAuxiliaryBlockEntity warehouse = warehouseTerminal();
        if (warehouse != null && migrateLegacyWarehouse()) {
            return warehouse.warehouseListingSnapshot();
        }
        return legacyWarehouse.snapshot();
    }

    public void configureListingOffer(String goodId, int basePrice,
                                      boolean saleMode, int unitPrice,
                                      int thresholdUnits,
                                      int minimumIntegrity) {
        PlayerTradeListing current = listing(goodId);
        if (current == null) {
            current = PlayerTradeListing.defaults(goodId, basePrice);
        }
        putListing(saleMode
            ? current.withSaleOffer(unitPrice, thresholdUnits)
            : current.withPurchaseOffer(unitPrice, thresholdUnits,
                minimumIntegrity));
    }

    public void putListing(PlayerTradeListing listing) {
        if (listing == null || listing.cargoGoodId().isBlank()) return;
        PlayerTradePointAuxiliaryBlockEntity warehouse = warehouseTerminal();
        if (warehouse != null && migrateLegacyWarehouse()) {
            warehouse.putWarehouseListing(listing);
            return;
        }
        PlayerTradeListing previous = legacyWarehouse.put(listing);
        markUpdated();
        if (previous == null
            || previous.purchasesEnabled() != listing.purchasesEnabled()
            || previous.salesEnabled() != listing.salesEnabled()) {
            syncBeaconMarker();
        }
    }

    /** Called by the warehouse after its authoritative inventory changes. */
    public void onWarehouseListingChanged(PlayerTradeListing previous,
                                          PlayerTradeListing current) {
        markUpdated();
        if (previous == null
            || previous.purchasesEnabled() != current.purchasesEnabled()
            || previous.salesEnabled() != current.salesEnabled()) {
            syncBeaconMarker();
        }
    }

    /** Warehouse offers disappeared together with their destroyed cargo. */
    public void onWarehouseInventoryDestroyed() {
        legacyWarehouse.clear();
        markUpdated();
        syncBeaconMarker();
    }

    public boolean hasPendingLegacyWarehouse() {
        return !legacyWarehouse.isEmpty();
    }

    private boolean migrateLegacyWarehouse() {
        if (legacyWarehouse.isEmpty()) return true;
        PlayerTradePointAuxiliaryBlockEntity warehouse = warehouseTerminal();
        if (warehouse == null) return false;
        List<PlayerTradeListing> legacy = legacyWarehouse.snapshot();
        if (!warehouse.importLegacyWarehouse(legacy)
            && !warehouse.warehouseContentEquals(legacy)) return false;
        legacyWarehouse.clear();
        markUpdated();
        return true;
    }

    private PlayerTradePointAuxiliaryBlockEntity warehouseTerminal() {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        BlockPos pos = components.get(
            PlayerTradePointComponentType.INVENTORY_TERMINAL);
        if (pos == null || !serverLevel.getChunkSource().hasChunk(
            pos.getX() >> 4, pos.getZ() >> 4)) return null;
        return serverLevel.getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity warehouse
            && warehouse.componentType()
                == PlayerTradePointComponentType.INVENTORY_TERMINAL
            && warehouse.isWorldUiStructureValid()
            && tradePointId.equals(warehouse.tradePointId())
            ? warehouse : null;
    }

    private void syncBeaconMarker() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BlockPos beaconPos = components.get(PlayerTradePointComponentType.BEACON);
        if (beaconPos == null || !serverLevel.getChunkSource().hasChunk(
            beaconPos.getX() >> 4, beaconPos.getZ() >> 4)) return;
        if (serverLevel.getBlockEntity(beaconPos)
            instanceof PlayerTradePointAuxiliaryBlockEntity beacon) {
            PlayerTradePointBeaconSync.update(serverLevel, beacon);
        }
    }

    public long walletBalance() {
        return settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            ? VoidSettlementUnitItem.balance(settlementUnit) : 0L;
    }

    public boolean hasSettlementUnit() {
        return settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get());
    }

    public boolean installSettlementUnit(ItemStack source) {
        if (source == null || source.isEmpty() || hasSettlementUnit()
            || !source.is(ModItems.VOID_SETTLEMENT_UNIT.get())) return false;
        settlementUnit = source.copyWithCount(1);
        open = false;
        markUpdated();
        return true;
    }

    /** The wallet is physically locked in place while trading is active. */
    public ItemStack removeSettlementUnit() {
        if (open || !hasSettlementUnit()) return ItemStack.EMPTY;
        ItemStack removed = settlementUnit;
        settlementUnit = ItemStack.EMPTY;
        markUpdated();
        return removed;
    }

    public boolean canCreditWallet(long amount) {
        return amount >= 0L
            && settlementUnit.is(ModItems.VOID_SETTLEMENT_UNIT.get())
            && VoidSettlementUnitItem.canStore(settlementUnit, amount);
    }

    public boolean debitWallet(long amount) {
        long balance = walletBalance();
        if (amount < 0L || balance < amount) return false;
        VoidSettlementUnitItem.setBalance(settlementUnit, balance - amount);
        markUpdated();
        return true;
    }

    public boolean creditWallet(long amount) {
        if (!canCreditWallet(amount)) return false;
        VoidSettlementUnitItem.setBalance(settlementUnit,
            walletBalance() + amount);
        markUpdated();
        return true;
    }

    @Override public void onLoad() { super.onLoad(); register(); }
    public void unregister() {
        if (level instanceof ServerLevel serverLevel) {
            unbindAllComponents();
            PlayerTradePointSavedData.get(serverLevel).remove(tradePointId);
        }
    }

    private void clearComponentBinding(PlayerTradePointComponentType type,
                                       BlockPos pos) {
        if (pos == null || !(level instanceof ServerLevel serverLevel)) return;
        if (type == PlayerTradePointComponentType.BEACON) {
            cn.or15.cargoverse.trademap.marker.PlayerTradePointBeaconSync
                .remove(serverLevel, pos);
        }
        if (!serverLevel.getChunkSource().hasChunk(pos.getX() >> 4,
            pos.getZ() >> 4)) return;
        if (serverLevel.getBlockEntity(pos)
            instanceof PlayerCargoTerminalBlockEntity cargoTerminal) {
            cargoTerminal.clearBindingFromCore(tradePointId);
        } else if (serverLevel.getBlockEntity(pos)
            instanceof PlayerTradeAreaMarkerBlockEntity marker) {
            marker.clearBindingFromCore(tradePointId);
        } else if (serverLevel.getBlockEntity(pos)
            instanceof PlayerTradePointAuxiliaryBlockEntity auxiliary) {
            auxiliary.clearBindingFromCore(tradePointId);
        }
    }
    private void register() {
        if (level instanceof ServerLevel serverLevel
            && ownerId.getLeastSignificantBits() != 0L) {
            PlayerTradePointSavedData.get(serverLevel).register(tradePointId,
                ownerId, serverLevel, worldPosition);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("TradePointId", tradePointId);
        tag.putUUID("OwnerId", ownerId);
        tag.putString("OwnerDisplayName", ownerDisplayName);
        tag.putString("TradePointDisplayName", tradePointDisplayName);
        tag.putBoolean("Open", open);
        tag.putInt("ReadinessMask", level instanceof ServerLevel
            ? readinessMask() : cachedReadinessMask);
        tag.putLong("TotalCargoThroughput", totalCargoThroughput);
        tag.putLong("TotalTradeValue", totalTradeValue);
        tag.putLong("NetProfit", netProfit);
        tag.putLong("UiRevision", uiRevision);
        CompoundTag componentTag = new CompoundTag();
        components.forEach((type, pos) ->
            componentTag.putLong(type.serializedName(), pos.asLong()));
        tag.put("Components", componentTag);
        if (!settlementUnit.isEmpty()) {
            tag.put("SettlementUnit", settlementUnit.save(registries));
        }
        if (!legacyWarehouse.isEmpty()) {
            tag.put("Listings", legacyWarehouse.write());
        }
        ListTag managerRows = new ListTag();
        for (PlayerTradeManager manager : managers.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("PlayerId", manager.playerId());
            row.putString("PlayerName", manager.playerName());
            managerRows.add(row);
        }
        tag.put("Managers", managerRows);
    }

    @Override protected void loadAdditional(CompoundTag tag,
                                             HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tradePointId = tag.hasUUID("TradePointId")
            ? tag.getUUID("TradePointId") : UUID.randomUUID();
        ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId")
            : new UUID(0L, 0L);
        ownerDisplayName = normalizeName(tag.getString("OwnerDisplayName"));
        tradePointDisplayName = normalizeName(
            tag.getString("TradePointDisplayName"));
        open = tag.getBoolean("Open");
        cachedReadinessMask = Math.max(0, tag.getInt("ReadinessMask"));
        totalCargoThroughput = Math.max(0L,
            tag.getLong("TotalCargoThroughput"));
        totalTradeValue = Math.max(0L, tag.getLong("TotalTradeValue"));
        netProfit = tag.getLong("NetProfit");
        uiRevision = Math.max(0L, tag.getLong("UiRevision"));
        components.clear();
        CompoundTag componentTag = tag.getCompound("Components");
        for (PlayerTradePointComponentType type
            : PlayerTradePointComponentType.values()) {
            if (componentTag.contains(type.serializedName(), Tag.TAG_LONG)) {
                components.put(type, BlockPos.of(
                    componentTag.getLong(type.serializedName())));
            }
        }
        settlementUnit = tag.contains("SettlementUnit", Tag.TAG_COMPOUND)
            ? ItemStack.parseOptional(registries,
                tag.getCompound("SettlementUnit")) : ItemStack.EMPTY;
        legacyWarehouse.read(tag, "Listings");
        managers.clear();
        ListTag managerRows = tag.getList("Managers", Tag.TAG_COMPOUND);
        for (int index = 0; index < managerRows.size() && index < 64; index++) {
            CompoundTag row = managerRows.getCompound(index);
            if (!row.hasUUID("PlayerId")) continue;
            UUID playerId = row.getUUID("PlayerId");
            if (playerId.equals(ownerId)) continue;
            PlayerTradeManager manager = new PlayerTradeManager(playerId,
                row.getString("PlayerName"));
            managers.put(playerId, manager);
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void markUpdated() {
        uiRevision = uiRevision == Long.MAX_VALUE ? 0L : uiRevision + 1L;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,
            getBlockState(), getBlockState(), 3);
    }

    private static String normalizeName(String value) {
        if (value == null) return "";
        String normalized = value.trim();
        return normalized.length() <= 64 ? normalized : normalized.substring(0, 64);
    }

    private static long saturatingAdd(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException ignored) {
            return right >= 0L ? Long.MAX_VALUE : Long.MIN_VALUE;
        }
    }
}
