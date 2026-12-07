package cn.or15.cargoverse.playertrade;

import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import net.minecraft.network.chat.Component;


/** Type-scoped display projection, not cargo identity or storage. Solid units are items; liquid units are mB.
 * Prices are per operation; storage amounts remain native. */
public record PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 int purchasePrice, int salePrice,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled, Component displayName, int operationStep) {
    public PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 int purchasePrice, int salePrice,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled, Component displayName) {
        this(cargoGoodId, units, capacity, purchasePrice, salePrice, purchasesEnabled, salesEnabled, displayName,cn.or15.cargoverse.cargo.content.CargoSelectors.kind(cargoGoodId).measure().transferStep());
    }
    public PlayerWarehouseRow {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId;
        displayName = displayName == null ? Component.empty() : displayName;
        if(operationStep<=0) throw new IllegalArgumentException("Invalid row operation step");
        capacity = Math.max(0, capacity);
        units = Math.clamp(units, 0, capacity);
        purchasePrice = Math.max(0, purchasePrice);
        salePrice = Math.max(0, salePrice);
    }

    public static PlayerWarehouseRow fromListing(PlayerTradeListing listing) {
        var good = CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(listing.cargoGoodId())).orElse(null);
        return new PlayerWarehouseRow(listing.cargoGoodId(), listing.units(), listing.capacity(),
            listing.purchasePrice(), listing.salePrice(), listing.purchasesEnabled(), listing.salesEnabled(),
            good == null ? Component.empty() : good.displayName(), good == null ? 1 : good.measure().transferStep());
    }

    public int purchasableUnits() {
        return purchasesEnabled ? capacity - units : 0;
    }
}
