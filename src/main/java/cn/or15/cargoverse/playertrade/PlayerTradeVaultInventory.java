package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.playertrade.item.ItemTradeOffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Offer configuration plus short-lived observations of external Create storage. No owned items. */
public final class PlayerTradeVaultInventory {
    public static final int MAX_OFFERS = 512;
    private final Map<ItemCargoIdentity, ItemTradeOffer> offers = new LinkedHashMap<>();
    private long sampledAt = Long.MIN_VALUE;
    private Object sampledHandler;
    private List<IItemHandlerModifiable> delegates = List.of();
    private IItemHandlerModifiable combined;
    private List<PlayerTradeListing> sampledRows = List.of();
    private String error = "";
    private CompoundTag invalidOffers;
    public String error() { return error; }
    public void invalidate() { sampledAt = Long.MIN_VALUE; sampledHandler = null; }
    public IItemHandlerModifiable resolve(ServerLevel level, UUID core) {
        if (level == null || core == null) return null;
        var handlers = new ArrayList<IItemHandlerModifiable>();
        int slots = 0;
        for (var vault : PlayerTradeStorageSavedData.get(level).resolve(level, core, PlayerWarehouseType.SOLID)) {
            var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, vault.getBlockPos(), Direction.UP);
            if (!(handler instanceof IItemHandlerModifiable modifiable) || handler.getSlots() < 0) continue;
            slots += handler.getSlots();
            if (slots > 16384) return null;
            handlers.add(modifiable);
        }
        if (handlers.isEmpty()) return null;
        if (!handlers.equals(delegates)) {
            delegates = List.copyOf(handlers);
            combined = new net.neoforged.neoforge.items.wrapper.CombinedInvWrapper(
                handlers.toArray(IItemHandlerModifiable[]::new));
        }
        return combined;
    }
    public void configure(ItemCargoIdentity identity, ItemTradeOffer offer) {
        if (!error.isEmpty()) throw new IllegalStateException(error);
        if (offer.equals(ItemTradeOffer.DISABLED)) { offers.remove(identity); invalidate(); return; }
        if (!offers.containsKey(identity) && offers.size() >= MAX_OFFERS)
            throw new IllegalStateException("Too many trade offers");
        long bytes = identity.components().sizeInBytes();
        for (var other : offers.keySet()) if (!other.equals(identity)) bytes += other.components().sizeInBytes();
        if (bytes > 2097152) throw new IllegalStateException("Offer metadata budget exceeded");
        offers.put(identity, offer); invalidate();
    }
    public ItemTradeOffer offer(ItemCargoIdentity identity) { return offers.getOrDefault(identity, ItemTradeOffer.DISABLED); }
    public int insertable(ServerLevel level, UUID core, ItemCargoIdentity identity, int requested) {
        var handler = resolve(level, core);
        if (handler == null || requested <= 0) return 0;
        ItemStack sample = identity.restore(level.registryAccess());
        int accepted = 0;
        for (int slot = 0; slot < handler.getSlots() && accepted < requested; slot++) {
            int amount = Math.min(requested - accepted, Math.min(sample.getMaxStackSize(), handler.getSlotLimit(slot)));
            if (amount <= 0) continue;
            ItemStack remainder = handler.insertItem(slot, sample.copyWithCount(amount), true);
            accepted += amount - remainder.getCount();
        }
        return accepted;
    }
    public VaultItemTransfer.Receipt transfer(ServerLevel level, UUID core, ItemCargoIdentity identity, int count, boolean insert) {
        var handler = resolve(level, core);
        if (handler == null || !error.isEmpty()) throw new IllegalStateException("Vault unavailable");
        var receipt = VaultItemTransfer.execute(handler, identity.restore(level.registryAccess()), count, insert);
        invalidate();
        return receipt;
    }
    public List<PlayerTradeListing> snapshot(ServerLevel level, UUID core) {
        var handler = resolve(level, core);
        long now = level == null ? 0 : level.getGameTime();
        if (handler == sampledHandler && sampledAt != Long.MIN_VALUE && now - sampledAt < 10) return sampledRows;
        // Group native stacks before serializing exact identities: repeated stacks need one codec round-trip.
        var stock = new LinkedHashMap<StackKey, Integer>();
        var space = new LinkedHashMap<StackKey, Integer>();
        var emptyLimits = new ArrayList<Integer>();
        if (handler != null && error.isEmpty()) for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack item = handler.getStackInSlot(slot);
            int limit = handler.getSlotLimit(slot);
            if (item.isEmpty()) { emptyLimits.add(limit); continue; }
            var key = new StackKey(item.copyWithCount(1));
            stock.merge(key, item.getCount(), Math::addExact);
            space.merge(key, Math.max(0, Math.min(limit, item.getMaxStackSize()) - item.getCount()), Math::addExact);
        }
        var rows = new LinkedHashMap<ItemCargoIdentity, PlayerTradeListing>();
        for (var entry : stock.entrySet()) {
            if (rows.size() >= MAX_OFFERS) break;
            try {
                var identity = ItemCargoIdentity.capture(entry.getKey().stack, level.registryAccess());
                rows.putIfAbsent(identity, row(identity, entry.getValue(), capacity(entry.getKey(), stock, space, emptyLimits)));
            } catch (RuntimeException notTransportable) {
                // Other valid vault items stay untouched, but cannot become cargo (e.g. occupied nested containers).
            }
        }
        // Stocked variants must remain editable; zero-stock purchase offers use any remaining projection space.
        for (var identity : offers.keySet()) {
            if (rows.size() >= MAX_OFFERS) break;
            if (rows.containsKey(identity)) continue;
            var key = new StackKey(identity.restore(level.registryAccess()));
            rows.put(identity, row(identity, stock.getOrDefault(key, 0), capacity(key, stock, space, emptyLimits)));
        }
        sampledRows = List.copyOf(rows.values()); sampledAt = now; sampledHandler = handler;
        return sampledRows;
    }
    private int capacity(StackKey key, Map<StackKey, Integer> stock, Map<StackKey, Integer> space, List<Integer> emptyLimits) {
        long total = stock.getOrDefault(key, 0) + (long)space.getOrDefault(key, 0);
        for (int limit : emptyLimits) total += Math.min(limit, key.stack.getMaxStackSize());
        return (int)Math.min(Integer.MAX_VALUE, total);
    }
    private PlayerTradeListing row(ItemCargoIdentity identity, int count, int capacity) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var option = data.option(identity, data.rules().resolve(identity.itemId()));
        var offer = offer(identity);
        return new PlayerTradeListing(option.id().toString(), count, capacity, offer.purchasePrice(), offer.salePrice(),
            offer.purchasesEnabled(), offer.salesEnabled());
    }
    public CompoundTag writeOffers() {
        if (invalidOffers != null) return invalidOffers.copy();
        var tag = new CompoundTag(); var rows = new ListTag();
        offers.forEach((identity, offer) -> {
            var row = new CompoundTag();
            row.putString("Item", identity.itemId().toString()); row.put("Components", identity.components());
            row.putInt("PurchasePrice", offer.purchasePrice()); row.putInt("SalePrice", offer.salePrice());
            row.putBoolean("PurchasesEnabled", offer.purchasesEnabled()); row.putBoolean("SalesEnabled", offer.salesEnabled());
            rows.add(row);
        });
        tag.put("Offers", rows); return tag;
    }
    public void readOffers(CompoundTag tag, HolderLookup.Provider registries) {
        offers.clear(); error = ""; invalidOffers = null; invalidate();
        var rows = tag.getList("Offers", Tag.TAG_COMPOUND);
        try {
            if (rows.size() > MAX_OFFERS) throw new IllegalArgumentException("Too many saved offers");
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getCompound(i);
                var identity = new ItemCargoIdentity(ResourceLocation.parse(row.getString("Item")), row.getCompound("Components"));
                identity.restore(registries);
                configure(identity, new ItemTradeOffer(row.getInt("PurchasePrice"), row.getInt("SalePrice"),
                    row.getBoolean("PurchasesEnabled"), row.getBoolean("SalesEnabled")));
            }
        } catch (RuntimeException invalid) {
            error = "Invalid trade offer configuration";
            invalidOffers = tag.copy();
            offers.clear();
        }
    }
    private record StackKey(ItemStack stack) {
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(stack); }
        @Override public boolean equals(Object other) {
            return other instanceof StackKey key && ItemStack.isSameItemSameComponents(stack, key.stack);
        }
    }
}
