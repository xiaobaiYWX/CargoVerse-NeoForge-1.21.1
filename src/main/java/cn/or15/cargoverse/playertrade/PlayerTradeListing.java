package cn.or15.cargoverse.playertrade;

/** One aggregate inventory row owned by a player-operated trade point. */
public record PlayerTradeListing(
    String cargoGoodId,
    int units,
    int capacity,
    double averageIntegrity,
    int purchasePrice,
    int salePrice,
    boolean purchasesEnabled,
    boolean salesEnabled
) {
    public static final int DEFAULT_CAPACITY = 1_000;

    public PlayerTradeListing {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId.trim();
        capacity = Math.max(1, capacity);
        units = Math.clamp(units, 0, capacity);
        averageIntegrity = Double.isFinite(averageIntegrity)
            ? Math.clamp(averageIntegrity, 0.0D, 1.0D) : 1.0D;
        if (units == 0) averageIntegrity = 1.0D;
        purchasePrice = Math.max(0, purchasePrice);
        salePrice = Math.max(0, salePrice);
    }

    public static PlayerTradeListing defaults(String cargoGoodId,
                                               int basePrice) {
        int price = Math.max(0, basePrice);
        return new PlayerTradeListing(cargoGoodId, 0, DEFAULT_CAPACITY,
            1.0D, price, price, false, false);
    }

    public PlayerTradeListing withConfiguration(int capacity,
                                                int purchasePrice,
                                                int salePrice,
                                                boolean purchasesEnabled,
                                                boolean salesEnabled) {
        return new PlayerTradeListing(cargoGoodId, units, capacity,
            averageIntegrity, purchasePrice, salePrice, purchasesEnabled,
            salesEnabled);
    }

    public PlayerTradeListing deposit(int amount, double integrity) {
        int added = Math.max(0, amount);
        if (added == 0 || units + (long) added > capacity) return this;
        double safeIntegrity = Double.isFinite(integrity)
            ? Math.clamp(integrity, 0.0D, 1.0D) : 0.0D;
        double blended = (units * averageIntegrity + added * safeIntegrity)
            / (units + (double) added);
        return new PlayerTradeListing(cargoGoodId, units + added, capacity,
            blended, purchasePrice, salePrice, purchasesEnabled, salesEnabled);
    }

    public PlayerTradeListing withdraw(int amount) {
        int removed = Math.max(0, amount);
        if (removed == 0 || removed > units) return this;
        return new PlayerTradeListing(cargoGoodId, units - removed, capacity,
            averageIntegrity, purchasePrice, salePrice, purchasesEnabled,
            salesEnabled);
    }
}
