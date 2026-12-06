package cn.or15.cargoverse.client.trademap;

/** Stable local-world seed for deterministic cosmetic placement. */
final class TradeMapPlacementSeed {
    private TradeMapPlacementSeed() {
    }

    static long fromKey(String key) {
        long hash = 0xCBF29CE484222325L;
        for (int index = 0; index < key.length(); index++) {
            hash ^= key.charAt(index);
            hash *= 0x100000001B3L;
        }
        return hash;
    }
}
