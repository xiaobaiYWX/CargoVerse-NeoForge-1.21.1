package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapHeightShadingTest {
    private static final int LAND = 0xFFE0A12B;

    @Test
    void changesBaseBrightnessOncePerHundredBlockLayer() {
        int below = shade(99);
        int above = shade(101);

        assertEquals(below, shade(1));
        assertEquals(above, shade(199));
        assertTrue(brightness(below) < brightness(above));
        assertTrue(brightness(above) - brightness(below) >= 18);
    }

    @Test
    void dependsOnlyOnAbsoluteHeight() {
        assertEquals(shade(100), shade(199));
        assertTrue(brightness(shade(99)) < brightness(shade(100)));
    }

    @Test
    void clampsExtremeHeightsWithoutOverflowingThePalette() {
        assertEquals(shade(-1_000), shade(-10_000));
        assertEquals(shade(1_000), shade(10_000));
    }

    private static int shade(int height) {
        return TradeMapHeightShading.apply(LAND, height);
    }

    private static int brightness(int argb) {
        return (argb >>> 16 & 0xFF) + (argb >>> 8 & 0xFF) + (argb & 0xFF);
    }
}
