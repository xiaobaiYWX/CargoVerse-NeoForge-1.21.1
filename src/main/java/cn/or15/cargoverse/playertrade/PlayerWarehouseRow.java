package cn.or15.cargoverse.playertrade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import java.util.ArrayList;
import java.util.List;

/** Type-scoped display projection, not cargo identity or storage. Solid units are items; liquid units are mB.
 * Prices are per operation; storage amounts remain native. */
public record PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 int purchasePrice, int salePrice,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled, String displayName, int operationStep) {
    public PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 int purchasePrice, int salePrice,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled, String displayName) {
        this(cargoGoodId, units, capacity, purchasePrice, salePrice, purchasesEnabled, salesEnabled, displayName,cn.or15.cargoverse.cargo.content.CargoSelectors.kind(cargoGoodId).measure().transferStep());
    }
    public PlayerWarehouseRow {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId;
        displayName=displayName==null ? "" : displayName.substring(0,Math.min(256,displayName.length()));
        if(operationStep<=0) throw new IllegalArgumentException("Invalid row operation step");
        capacity = Math.max(0, capacity);
        units = Math.clamp(units, 0, capacity);
        purchasePrice = Math.max(0, purchasePrice);
        salePrice = Math.max(0, salePrice);
    }

    public static PlayerWarehouseRow fromListing(PlayerTradeListing listing) {
        return new PlayerWarehouseRow(listing.cargoGoodId(), listing.units(),
            listing.capacity(),
            listing.purchasePrice(), listing.salePrice(),
            listing.purchasesEnabled(),
            listing.salesEnabled(), cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
                .good(net.minecraft.resources.ResourceLocation.tryParse(listing.cargoGoodId())).map(value -> value.displayName()).orElse(listing.cargoGoodId()), cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
                .good(net.minecraft.resources.ResourceLocation.tryParse(listing.cargoGoodId())).map(value->value.measure().transferStep()).orElse(1));
    }

    public int sellableUnits() {
        return salesEnabled ? units : 0;
    }

    public int purchasableUnits() {
        return purchasesEnabled ? capacity - units : 0;
    }
    public static ListTag writeRows(List<PlayerWarehouseRow> rows) {
        ListTag list = new ListTag();
        for (PlayerWarehouseRow row : rows) {
            CompoundTag entry = new CompoundTag();
            entry.putString("ItemCargoKey", row.cargoGoodId());
            entry.putString("ItemName",row.displayName());
            entry.putInt("OperationStep",row.operationStep());
            entry.putInt("Units", row.units());
            entry.putInt("Capacity", row.capacity());
            entry.putInt("PurchasePrice", row.purchasePrice());
            entry.putInt("SalePrice", row.salePrice());
            entry.putBoolean("Purchases", row.purchasesEnabled());
            entry.putBoolean("Sales", row.salesEnabled());
            list.add(entry);
        }
        return list;
    }

    public static List<PlayerWarehouseRow> readRows(ListTag list) {
        List<PlayerWarehouseRow> rows = new ArrayList<>();
        for (int index = 0; index < Math.min(list.size(), 512);
             index++) {
            CompoundTag entry = list.getCompound(index);
            rows.add(new PlayerWarehouseRow(entry.getString("ItemCargoKey"),
                entry.getInt("Units"), entry.getInt("Capacity"),
                entry.getInt("PurchasePrice"),
                entry.getInt("SalePrice"),
                entry.getBoolean("Purchases"), entry.getBoolean("Sales"),entry.getString("ItemName"),Math.max(1,entry.getInt("OperationStep"))));
        }
        return List.copyOf(rows);
    }
}
