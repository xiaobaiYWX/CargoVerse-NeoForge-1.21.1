package cn.or15.cargoverse.cargo;

/** Equipment compatibility and resolved capacity for one cargo good. */
public record CargoCompatibilitySnapshot(String goodId, int capacity) {
    public CargoCompatibilitySnapshot {
        goodId = goodId == null ? "" : goodId.trim();
        capacity = Math.max(0, capacity);
    }
}
