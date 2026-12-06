package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapHeightShadowTest {
    @Test
    void mapsHeightAboveSeaLevelToACappedLodAwareOffset() {
        assertEquals(5, TradeMapHeightShadow.offsetPixels(64, 1));
        assertEquals(5, TradeMapHeightShadow.offsetPixels(79, 1));
        assertEquals(6, TradeMapHeightShadow.offsetPixels(80, 1));
        assertEquals(9, TradeMapHeightShadow.offsetPixels(128, 1));
        assertEquals(3, TradeMapHeightShadow.offsetPixels(128, 4));
        assertEquals(TradeMapHeightShadow.MAX_OFFSET_PIXELS,
            TradeMapHeightShadow.offsetPixels(Integer.MAX_VALUE, 1));
    }

    @Test
    void compositesALowOpacityBlackShadowWithoutChangingAlpha() {
        int source = 0xFFC08040;
        int shadowed = TradeMapHeightShadow.apply(source);

        assertEquals(0xFF, shadowed >>> 24);
        assertTrue(brightness(shadowed) < brightness(source));
        assertEquals(0xFF956331, shadowed);
    }

    private static int brightness(int argb) {
        return (argb >>> 16 & 0xFF) + (argb >>> 8 & 0xFF) + (argb & 0xFF);
    }
}
