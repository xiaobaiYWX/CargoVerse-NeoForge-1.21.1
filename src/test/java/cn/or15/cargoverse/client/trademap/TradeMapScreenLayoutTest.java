package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapScreenLayoutTest {
    @Test
    void centersAThreeByTwoMapInWideScreens() {
        int[] bounds = TradeMapScreen.mapViewportBounds(1920, 1080);

        assertEquals((bounds[3] - bounds[1]) * 3,
            (bounds[2] - bounds[0]) * 2);
        assertTrue(Math.abs(bounds[0] + bounds[2] - 1920) <= 1);
        int availableCenterTwice = 28 + (1080 - 22);
        assertTrue(Math.abs(bounds[1] + bounds[3] - availableCenterTwice) <= 1);
    }

    @Test
    void centersAThreeByTwoMapInTallScreens() {
        int[] bounds = TradeMapScreen.mapViewportBounds(800, 1200);

        assertEquals((bounds[3] - bounds[1]) * 3,
            (bounds[2] - bounds[0]) * 2);
        assertTrue(Math.abs(bounds[0] + bounds[2] - 800) <= 1);
        int availableCenterTwice = 28 + (1200 - 22);
        assertTrue(Math.abs(bounds[1] + bounds[3] - availableCenterTwice) <= 1);
    }
}
