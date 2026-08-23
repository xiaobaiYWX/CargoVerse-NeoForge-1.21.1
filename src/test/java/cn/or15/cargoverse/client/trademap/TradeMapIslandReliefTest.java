package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapIslandReliefTest {
    @Test
    void usesDarkSideAndNearBlackOutline() {
        int land = 0xFFE0A12B;
        int side = TradeMapIslandRelief.apply(land, 1, false);
        int outline = TradeMapIslandRelief.apply(land, 1, true);

        assertTrue(brightness(outline) < brightness(side));
        assertTrue(brightness(side) < brightness(land));
        assertEquals(side, TradeMapIslandRelief.apply(land, 4, false));
        assertEquals(land, TradeMapIslandRelief.apply(land, 0, true));
    }

    private static int brightness(int argb) {
        return (argb >>> 16 & 0xFF) + (argb >>> 8 & 0xFF) + (argb & 0xFF);
    }
}
