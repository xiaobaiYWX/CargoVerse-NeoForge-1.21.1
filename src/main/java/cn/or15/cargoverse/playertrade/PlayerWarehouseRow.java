package cn.or15.cargoverse.playertrade;

/** Compact client-synced row shown on the player warehouse terminal. */
public record PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 double averageIntegrity,
                                 int purchasePrice, int salePrice,
                                 int saleReserveUnits,
                                 int purchaseTargetUnits,
                                 int minimumPurchaseIntegrity,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled) {
    public PlayerWarehouseRow {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId;
        capacity = PlayerTradeListing.MAX_CAPACITY;
        units = Math.clamp(units, 0, capacity);
        averageIntegrity = Double.isFinite(averageIntegrity)
            ? Math.clamp(averageIntegrity, 0.0D, 1.0D) : 1.0D;
        purchasePrice = Math.max(0, purchasePrice);
        salePrice = Math.max(0, salePrice);
        saleReserveUnits = Math.clamp(saleReserveUnits, 0, capacity);
        purchaseTargetUnits = Math.clamp(purchaseTargetUnits, 0, capacity);
        minimumPurchaseIntegrity = Math.clamp(minimumPurchaseIntegrity, 0,
            100);
    }

    public static PlayerWarehouseRow fromListing(PlayerTradeListing listing) {
        return new PlayerWarehouseRow(listing.cargoGoodId(), listing.units(),
            listing.capacity(), listing.averageIntegrity(),
            listing.purchasePrice(), listing.salePrice(),
            listing.saleReserveUnits(), listing.purchaseTargetUnits(),
            listing.minimumPurchaseIntegrity(), listing.purchasesEnabled(),
            listing.salesEnabled());
    }

    public static PlayerWarehouseRow unconfigured(String cargoGoodId,
                                                   int baseValue) {
        return fromListing(PlayerTradeListing.defaults(cargoGoodId,
            baseValue));
    }

    public int sellableUnits() {
        return salesEnabled ? Math.max(0, units - saleReserveUnits) : 0;
    }

    public int purchasableUnits() {
        return purchasesEnabled ? Math.max(0, purchaseTargetUnits - units) : 0;
    }
}
