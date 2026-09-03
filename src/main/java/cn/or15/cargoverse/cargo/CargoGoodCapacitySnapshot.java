package cn.or15.cargoverse.cargo;

/**
 * Resolved capacity override captured for one known CargoGood at manufacture
 * time. This is not a compatibility whitelist; CargoClass owns permission.
 */
public record CargoGoodCapacitySnapshot(String goodId, int capacity) {
    public CargoGoodCapacitySnapshot {
        goodId = goodId == null ? "" : goodId.trim();
        capacity = Math.max(0, capacity);
    }
}
