package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.playertrade.PlayerTradeListing;
import cn.or15.cargoverse.playertrade.PlayerTradePointBoundComponent;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.registry.ModItems;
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
    private long totalTradeValue;
    private long netProfit;
    private long uiRevision;
    private ItemStack settlementUnit = ItemStack.EMPTY;
    private final Map<PlayerTradePointComponentType, BlockPos> components =
        new EnumMap<>(PlayerTradePointComponentType.class);
    private final Map<String, PlayerTradeListing> listings =
        new LinkedHashMap<>();

    public PlayerTradePointBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYER_TRADE_POINT.get(), pos, state);
    }

    public UUID tradePointId() { return tradePointId; }
    public UUID ownerId() { return ownerId; }
    public String ownerDisplayName() { return ownerDisplayName; }
    public String tradePointDisplayName() { return tradePointDisplayName; }
    @Override public long uiRevision() { return uiRevision; }
    public long totalTradeValue() { return totalTradeValue; }
    public long netProfit() { return netProfit; }
    public boolean isOwner(Player player) {
        return player != null && ownerId.equals(player.getUUID());
    }
    public boolean isOpen() { return open; }
    public boolean isOperational() {
        return open && readinessMask() == requiredReadinessMask();
    }
    public boolean hasStock() {
        return listings.values().stream().anyMatch(value -> value.units() > 0);
    }
    public boolean handlesCargo() {
        return isOperational() && listings.values().stream().anyMatch(value ->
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
        if (readinessMask() != requiredReadinessMask()) return false;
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

    public void recordTrade(long value, long profitDelta) {
        if (value <= 0L && profitDelta == 0L) return;
        totalTradeValue = saturatingAdd(totalTradeValue, Math.max(0L, value));
        netProfit = saturatingAdd(netProfit, profitDelta);
        markUpdated();
    }

    public void bindComponent(PlayerTradePointComponentType type,
                              BlockPos pos) {
        if (type == null || pos == null) return;
        BlockPos previous = components.put(type, pos.immutable());
        if (!pos.equals(previous)) {
            clearComponentBinding(type, previous);
            open = false;
            markUpdated();
        }
    }

    public void unbindComponent(PlayerTradePointComponentType type,
                                BlockPos pos) {
        if (type == null || pos == null || !pos.equals(components.get(type))) {
            return;
        }
        components.remove(type);
        open = false;
        markUpdated();
    }

    public boolean isBoundComponent(PlayerTradePointComponentType type,
                                    BlockPos pos) {
        return type != null && pos != null && pos.equals(components.get(type));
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
            if (serverLevel.getBlockEntity(pos)
                instanceof PlayerTradePointBoundComponent component
                && type == component.componentType()
                && tradePointId.equals(component.tradePointId())) {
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
        return (1 << (PlayerTradePointComponentType.values().length + 1)) - 1;
    }

    public static void serverTick(ServerLevel level, BlockPos pos,
                                  BlockState state,
                                  PlayerTradePointBlockEntity core) {
        if (level.getGameTime() % 20L != 0L) return;
        int previousMask = core.cachedReadinessMask;
        int currentMask = core.readinessMask();
        if (core.open && currentMask != requiredReadinessMask()) {
            core.open = false;
            core.markUpdated();
        } else if (previousMask != currentMask) {
            core.markUpdated();
        }
    }

    public PlayerTradeListing listing(String goodId) {
        return listings.get(goodId);
    }

    public PlayerTradeListing listingOrCreate(String goodId, int basePrice) {
        PlayerTradeListing current = listings.get(goodId);
        if (current != null) return current;
        PlayerTradeListing created = PlayerTradeListing.defaults(goodId,
            basePrice);
        listings.put(goodId, created);
        markUpdated();
        return created;
    }

    public void putListing(PlayerTradeListing listing) {
        if (listing == null || listing.cargoGoodId().isBlank()) return;
        listings.put(listing.cargoGoodId(), listing);
        markUpdated();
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
            PlayerTradePointSavedData.get(serverLevel).remove(tradePointId);
            Map.copyOf(components).forEach(this::clearComponentBinding);
            components.clear();
            open = false;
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
        ListTag rows = new ListTag();
        for (PlayerTradeListing listing : listings.values()) {
            CompoundTag row = new CompoundTag();
            row.putString("Good", listing.cargoGoodId());
            row.putInt("Units", listing.units());
            row.putInt("Capacity", listing.capacity());
            row.putDouble("Integrity", listing.averageIntegrity());
            row.putInt("PurchasePrice", listing.purchasePrice());
            row.putInt("SalePrice", listing.salePrice());
            row.putBoolean("PurchasesEnabled", listing.purchasesEnabled());
            row.putBoolean("SalesEnabled", listing.salesEnabled());
            rows.add(row);
        }
        tag.put("Listings", rows);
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
        listings.clear();
        ListTag rows = tag.getList("Listings", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            PlayerTradeListing listing = new PlayerTradeListing(
                row.getString("Good"), row.getInt("Units"),
                row.getInt("Capacity"), row.getDouble("Integrity"),
                row.getInt("PurchasePrice"), row.getInt("SalePrice"),
                row.getBoolean("PurchasesEnabled"),
                row.getBoolean("SalesEnabled"));
            if (!listing.cargoGoodId().isBlank()) {
                listings.put(listing.cargoGoodId(), listing);
            }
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
