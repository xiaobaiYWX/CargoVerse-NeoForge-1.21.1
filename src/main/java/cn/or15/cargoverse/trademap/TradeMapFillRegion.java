package cn.or15.cargoverse.trademap;

/** Stable semantic fill regions shared by future map content and navigation adapters. */
public enum TradeMapFillRegion {
    UNEXPLORED(0), VOID(1), WATER(2), LAVA(3), LAND(4);

    private final int persistentId;

    TradeMapFillRegion(int persistentId) {
        this.persistentId = persistentId;
    }

    public int persistentId() {
        return this.persistentId;
    }

    public static TradeMapFillRegion fromPersistentId(int id) {
        return switch (id) {
            case 1 -> VOID;
            case 2 -> WATER;
            case 3 -> LAVA;
            case 4 -> LAND;
            default -> UNEXPLORED;
        };
    }
}
