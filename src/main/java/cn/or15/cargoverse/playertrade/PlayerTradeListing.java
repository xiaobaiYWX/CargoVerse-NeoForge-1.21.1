package cn.or15.cargoverse.playertrade;

/** One aggregate inventory row owned by a player-operated trade point. */
public record PlayerTradeListing(
    String cargoGoodId,
    int units,
    int capacity,
    double averageIntegrity,
    int purchasePrice,
    int salePrice,
    int saleReserveUnits,
    int purchaseTargetUnits,
    int minimumPurchaseIntegrity,
    boolean purchasesEnabled,
    boolean salesEnabled
) {
    public static final int MAX_CAPACITY = 5_000;

    public PlayerTradeListing {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId.trim();
        capacity = MAX_CAPACITY;
        units = Math.clamp(units, 0, capacity);
        averageIntegrity = Double.isFinite(averageIntegrity)
            ? Math.clamp(averageIntegrity, 0.0D, 1.0D) : 1.0D;
        if (units == 0) averageIntegrity = 1.0D;
        purchasePrice = Math.max(0, purchasePrice);
        salePrice = Math.max(0, salePrice);
        saleReserveUnits = Math.clamp(saleReserveUnits, 0, capacity);
        purchaseTargetUnits = Math.clamp(purchaseTargetUnits, 0, capacity);
        minimumPurchaseIntegrity = Math.clamp(minimumPurchaseIntegrity, 0,
            100);
    }

    /** Compatibility constructor for older callers without offer thresholds. */
    public PlayerTradeListing(String cargoGoodId, int units, int capacity,
                              double averageIntegrity, int purchasePrice,
                              int salePrice, boolean purchasesEnabled,
                              boolean salesEnabled) {
        this(cargoGoodId, units, capacity, averageIntegrity, purchasePrice,
            salePrice, 0, purchasesEnabled ? capacity : 0, 0,
            purchasesEnabled, salesEnabled);
    }

    public static PlayerTradeListing defaults(String cargoGoodId,
                                               int basePrice) {
        int price = Math.max(0, basePrice);
        return new PlayerTradeListing(cargoGoodId, 0, MAX_CAPACITY,
            1.0D, price, price, 0, 0, 0, false, false);
    }

    public PlayerTradeListing withConfiguration(int capacity,
                                                int purchasePrice,
                                                int salePrice,
                                                boolean purchasesEnabled,
                                                boolean salesEnabled) {
        return new PlayerTradeListing(cargoGoodId, units, capacity,
            averageIntegrity, purchasePrice, salePrice, saleReserveUnits,
            purchaseTargetUnits, minimumPurchaseIntegrity, purchasesEnabled,
            salesEnabled);
    }

    public PlayerTradeListing withPurchaseOffer(int price,
                                                int targetUnits,
                                                int minimumIntegrity) {
        int target = Math.clamp(targetUnits, 0, MAX_CAPACITY);
        return new PlayerTradeListing(cargoGoodId, units, MAX_CAPACITY,
            averageIntegrity, price, salePrice, saleReserveUnits,
            target, minimumIntegrity, target > 0, salesEnabled);
    }

    public PlayerTradeListing withSaleOffer(int price, int reserveUnits) {
        int reserve = Math.clamp(reserveUnits, 0, MAX_CAPACITY);
        return new PlayerTradeListing(cargoGoodId, units, MAX_CAPACITY,
            averageIntegrity, purchasePrice, price, reserve,
            purchaseTargetUnits, minimumPurchaseIntegrity, purchasesEnabled,
            true);
    }

    public int sellableUnits() {
        return salesEnabled ? Math.max(0, units - saleReserveUnits) : 0;
    }

    public int purchasableUnits() {
        return purchasesEnabled ? Math.max(0, purchaseTargetUnits - units) : 0;
    }

    public PlayerTradeListing deposit(int amount, double integrity) {
        int added = Math.max(0, amount);
        if (added == 0 || units + (long) added > capacity) return this;
        double safeIntegrity = Double.isFinite(integrity)
            ? Math.clamp(integrity, 0.0D, 1.0D) : 0.0D;
        double blended = (units * averageIntegrity + added * safeIntegrity)
            / (units + (double) added);
        return new PlayerTradeListing(cargoGoodId, units + added, capacity,
            blended, purchasePrice, salePrice, saleReserveUnits,
            purchaseTargetUnits, minimumPurchaseIntegrity, purchasesEnabled,
            salesEnabled);
    }

    public PlayerTradeListing withdraw(int amount) {
        int removed = Math.max(0, amount);
        if (removed == 0 || removed > units) return this;
        return new PlayerTradeListing(cargoGoodId, units - removed, capacity,
            averageIntegrity, purchasePrice, salePrice, saleReserveUnits,
            purchaseTargetUnits, minimumPurchaseIntegrity, purchasesEnabled,
            salesEnabled);
    }
}
