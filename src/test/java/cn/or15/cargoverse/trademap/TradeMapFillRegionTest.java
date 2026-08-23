package cn.or15.cargoverse.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapFillRegionTest {
    @Test
    void persistentIdsAreStableAndRoundTrip() {
        assertEquals(0, TradeMapFillRegion.UNEXPLORED.persistentId());
        assertEquals(1, TradeMapFillRegion.VOID.persistentId());
        assertEquals(2, TradeMapFillRegion.WATER.persistentId());
        assertEquals(3, TradeMapFillRegion.LAVA.persistentId());
        assertEquals(4, TradeMapFillRegion.LAND.persistentId());
        for (TradeMapFillRegion region : TradeMapFillRegion.values()) {
            assertEquals(region, TradeMapFillRegion.fromPersistentId(region.persistentId()));
        }
    }
}
