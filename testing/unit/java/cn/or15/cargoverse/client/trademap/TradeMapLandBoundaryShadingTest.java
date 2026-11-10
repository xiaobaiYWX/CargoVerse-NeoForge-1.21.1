package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapLandBoundaryShadingTest {
    @Test
    void usesNearBlackEdgeAndTwoEqualTransitionPixelsOnlyOnLand() {
        int land = 0xFFE0A12B;
        int water = 0xFF2585D8;
        int boundary = TradeMapLandBoundaryShading.apply(TradeMapFillRegion.LAND, land, 1);
        int transitionOne = TradeMapLandBoundaryShading.apply(TradeMapFillRegion.LAND, land, 2);
        int transitionTwo = TradeMapLandBoundaryShading.apply(TradeMapFillRegion.LAND, land, 3);

        assertTrue(brightness(boundary) < brightness(land) / 10);
        assertEquals(transitionOne, transitionTwo);
        assertTrue(brightness(boundary) < brightness(transitionOne));
        assertEquals(land, TradeMapLandBoundaryShading.apply(TradeMapFillRegion.LAND, land, 4));
        assertEquals(water, TradeMapLandBoundaryShading.apply(TradeMapFillRegion.WATER, water, 1));
    }

    private static int brightness(int argb) {
        return (argb >>> 16 & 0xFF) + (argb >>> 8 & 0xFF) + (argb & 0xFF);
    }
}
