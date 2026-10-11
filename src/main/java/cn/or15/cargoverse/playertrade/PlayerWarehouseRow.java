package cn.or15.cargoverse.playertrade;

/** Compact client-synced row shown on the player warehouse terminal. */
public record PlayerWarehouseRow(String cargoGoodId, int units, int capacity,
                                 double averageIntegrity,
                                 boolean purchasesEnabled,
                                 boolean salesEnabled) {
    public PlayerWarehouseRow {
        cargoGoodId = cargoGoodId == null ? "" : cargoGoodId;
        capacity = Math.max(1, capacity);
        units = Math.clamp(units, 0, capacity);
        averageIntegrity = Double.isFinite(averageIntegrity)
            ? Math.clamp(averageIntegrity, 0.0D, 1.0D) : 1.0D;
    }
}
