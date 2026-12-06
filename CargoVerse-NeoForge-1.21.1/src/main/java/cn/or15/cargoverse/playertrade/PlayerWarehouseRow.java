package cn.or15.cargoverse.playertrade;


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

    public int purchasableUnits() {
        return purchasesEnabled ? capacity - units : 0;
    }
}
