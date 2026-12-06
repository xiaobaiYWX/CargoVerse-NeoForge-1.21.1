package cn.or15.cargoverse.network;

import cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog;

/** Reject oversized lists instead of silently truncating and misaligning packet fields. */
public final class CargoGoodNetworkLimits {
    private CargoGoodNetworkLimits() {}

    public static int goodsCount(int count) {
        return count(count, ItemCargoPresentationCatalog.MAX_GOODS);
    }

    public static int count(int count, int maximum) {
        if (count < 0 || count > maximum) {
            throw new IllegalArgumentException("Invalid cargo list count " + count + " (maximum " + maximum + ")");
        }
        return count;
    }
}
