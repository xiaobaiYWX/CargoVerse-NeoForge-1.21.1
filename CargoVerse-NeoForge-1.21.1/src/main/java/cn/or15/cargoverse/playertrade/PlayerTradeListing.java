package cn.or15.cargoverse.playertrade;

/** Exact item stock plus its independent quotation. No reserves or purchase targets. */
public record PlayerTradeListing(String cargoGoodId, int units, int capacity, int purchasePrice,
                                  int salePrice, boolean purchasesEnabled, boolean salesEnabled) {
    public PlayerTradeListing {
        if (cargoGoodId == null || units < 0 || purchasePrice < 0 || salePrice < 0)
            throw new IllegalArgumentException("Invalid item offer");
        capacity = Math.max(units, capacity);
    }
    public static PlayerTradeListing defaults(String key) {
        return new PlayerTradeListing(key, 0, 0, 0, 0, false, false);
    }
    public PlayerTradeListing withPurchaseOffer(int price, boolean enabled) {
        return new PlayerTradeListing(cargoGoodId, units, capacity, enabled ? price : 0, salePrice, enabled, salesEnabled);
    }
    public PlayerTradeListing withSaleOffer(int price, boolean enabled) {
        return new PlayerTradeListing(cargoGoodId, units, capacity, purchasePrice, enabled ? price : 0, purchasesEnabled, enabled);
    }
    public int sellableUnits() { return salesEnabled ? units : 0; }
    public int purchasableUnits() { return purchasesEnabled ? capacity - units : 0; }
    public PlayerTradeListing deposit(int count) {
        return new PlayerTradeListing(cargoGoodId, Math.addExact(units, count), capacity, purchasePrice,
            salePrice, purchasesEnabled, salesEnabled);
    }
    public PlayerTradeListing withdraw(int count) { return deposit(-count); }
}
