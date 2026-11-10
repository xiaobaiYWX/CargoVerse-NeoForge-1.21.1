package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class TradeMapRasterUtilityTest {
    @Test
    void placementSeedIsStableAndWorldSpecific() {
        assertEquals(TradeMapPlacementSeed.fromKey("world/dimension"),
            TradeMapPlacementSeed.fromKey("world/dimension"));
        assertNotEquals(TradeMapPlacementSeed.fromKey("world/dimension"),
            TradeMapPlacementSeed.fromKey("other/dimension"));
    }

    @Test
    void compositesStraightAlphaOverOpaqueMapPixels() {
        assertEquals(0xFF7F0080,
            TradeMapColorComposite.over(0x7FFF0000, 0xFF0000FF));
    }
}
