package cn.or15.cargoverse.playertrade;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Persistent, non-item inventory owned by a placed player warehouse terminal.
 * Cargo stored here must only move through the cargo transfer services.
 */
public final class PlayerTradeWarehouseInventory {
    private final Map<String, PlayerTradeListing> listings =
        new LinkedHashMap<>();

    public PlayerTradeListing listing(String goodId) {
        return listings.get(goodId);
    }

    public List<PlayerTradeListing> snapshot() {
        return List.copyOf(listings.values());
    }

    public boolean isEmpty() {
        return listings.isEmpty();
    }

    public boolean hasStock() {
        return listings.values().stream().anyMatch(row -> row.units() > 0);
    }

    public PlayerTradeListing put(PlayerTradeListing listing) {
        if (listing == null || listing.cargoGoodId().isBlank()) return null;
        return listings.put(listing.cargoGoodId(), listing);
    }

    public boolean replaceIfEmpty(Collection<PlayerTradeListing> source) {
        if (!listings.isEmpty() || source == null || source.isEmpty()) {
            return false;
        }
        for (PlayerTradeListing listing : source) put(listing);
        return !listings.isEmpty();
    }

    public boolean contentEquals(Collection<PlayerTradeListing> other) {
        return other != null && snapshot().equals(List.copyOf(other));
    }

    public void clear() {
        listings.clear();
    }

    public ListTag write() {
        ListTag rows = new ListTag();
        for (PlayerTradeListing listing : listings.values()) {
            CompoundTag row = new CompoundTag();
            row.putString("Good", listing.cargoGoodId());
            row.putInt("Units", listing.units());
            row.putInt("Capacity", listing.capacity());
            row.putDouble("Integrity", listing.averageIntegrity());
            row.putInt("PurchasePrice", listing.purchasePrice());
            row.putInt("SalePrice", listing.salePrice());
            row.putInt("SaleReserveUnits", listing.saleReserveUnits());
            row.putInt("PurchaseTargetUnits", listing.purchaseTargetUnits());
            row.putInt("MinimumPurchaseIntegrity",
                listing.minimumPurchaseIntegrity());
            row.putBoolean("PurchasesEnabled", listing.purchasesEnabled());
            row.putBoolean("SalesEnabled", listing.salesEnabled());
            rows.add(row);
        }
        return rows;
    }

    public void read(CompoundTag owner, String key) {
        listings.clear();
        if (owner == null || !owner.contains(key, Tag.TAG_LIST)) return;
        ListTag rows = owner.getList(key, Tag.TAG_COMPOUND);
        for (int index = 0; index < rows.size(); index++) {
            CompoundTag row = rows.getCompound(index);
            PlayerTradeListing listing = new PlayerTradeListing(
                row.getString("Good"), row.getInt("Units"),
                PlayerTradeListing.MAX_CAPACITY,
                row.getDouble("Integrity"), row.getInt("PurchasePrice"),
                row.getInt("SalePrice"),
                row.contains("SaleReserveUnits", Tag.TAG_INT)
                    ? row.getInt("SaleReserveUnits") : 0,
                row.contains("PurchaseTargetUnits", Tag.TAG_INT)
                    ? row.getInt("PurchaseTargetUnits")
                    : row.getBoolean("PurchasesEnabled")
                        ? row.getInt("Capacity") : 0,
                row.contains("MinimumPurchaseIntegrity", Tag.TAG_INT)
                    ? row.getInt("MinimumPurchaseIntegrity") : 0,
                row.getBoolean("PurchasesEnabled"),
                row.getBoolean("SalesEnabled"));
            put(listing);
        }
    }
}
