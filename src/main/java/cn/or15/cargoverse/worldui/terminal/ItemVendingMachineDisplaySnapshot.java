package cn.or15.cargoverse.worldui.terminal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.List;

/** Client-synchronised catalog shown by the large item vending machine. */
public record ItemVendingMachineDisplaySnapshot(
    int selectedIndex, int offerCount, int page, int pageCount,
    int quantity, long totalPrice, String currencyName,
    List<Row> rows
) {
    public static final ItemVendingMachineDisplaySnapshot EMPTY =
        new ItemVendingMachineDisplaySnapshot(0, 0, 0, 0, 1, 0L, "",
            List.of());

    public ItemVendingMachineDisplaySnapshot {
        selectedIndex = Math.max(0, selectedIndex);
        offerCount = Math.max(0, offerCount);
        page = Math.max(0, page);
        pageCount = Math.max(0, pageCount);
        quantity = Math.clamp(quantity, 1, 10);
        totalPrice = Math.max(0L, totalPrice);
        currencyName = safe(currencyName);
        rows = List.copyOf(rows == null ? List.of() : rows.stream()
            .limit(5).toList());
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("SelectedIndex", selectedIndex);
        tag.putInt("OfferCount", offerCount);
        tag.putInt("Page", page);
        tag.putInt("PageCount", pageCount);
        tag.putInt("Quantity", quantity);
        tag.putLong("TotalPrice", totalPrice);
        tag.putString("CurrencyName", currencyName);
        ListTag list = new ListTag();
        rows.forEach(row -> list.add(row.write()));
        tag.put("Rows", list);
        return tag;
    }

    public static ItemVendingMachineDisplaySnapshot read(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return EMPTY;
        ListTag list = tag.getList("Rows", Tag.TAG_COMPOUND);
        java.util.ArrayList<Row> rows = new java.util.ArrayList<>();
        for (int index = 0; index < Math.min(5, list.size()); index++) {
            rows.add(Row.read(list.getCompound(index)));
        }
        return new ItemVendingMachineDisplaySnapshot(
            tag.getInt("SelectedIndex"), tag.getInt("OfferCount"),
            tag.getInt("Page"), tag.getInt("PageCount"),
            tag.getInt("Quantity"), tag.getLong("TotalPrice"),
            tag.getString("CurrencyName"), rows);
    }

   public record Row(String offerId, String itemId, String itemName,
                      String remainingStock, boolean selected,
                      boolean stockAvailable) {
        public Row {
            offerId = safe(offerId);
            itemId = safe(itemId);
            itemName = safe(itemName);
            remainingStock = safe(remainingStock);
        }

        CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("OfferId", offerId);
            tag.putString("ItemId", itemId);
            tag.putString("ItemName", itemName);
            tag.putString("RemainingStock", remainingStock);
            tag.putBoolean("Selected", selected);
            tag.putBoolean("StockAvailable", stockAvailable);
            return tag;
        }

        static Row read(CompoundTag tag) {
            return new Row(tag.getString("OfferId"), tag.getString("ItemId"),
                tag.getString("ItemName"), tag.getString("RemainingStock"),
                tag.getBoolean("Selected"),
                tag.getBoolean("StockAvailable"));
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
