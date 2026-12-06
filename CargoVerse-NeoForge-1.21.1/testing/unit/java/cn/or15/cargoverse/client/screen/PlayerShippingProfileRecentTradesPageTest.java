package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerShippingProfileRecentTradesPageTest {
    @Test
    void eachButtonUsesItsOwnRowAndBookOrigin() {
        assertEquals(0, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 235, 100, 200, 3));
        assertEquals(1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 301, 100, 200, 3));
        assertEquals(2, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 367, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(262, 235, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 245, 100, 200, 3));
    }

    @Test
    void emptySlotsAndStationTextAreNotButtons() {
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 235, 100, 200, 0));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 301, 100, 200, 1));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(250, 367, 100, 200, 2));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(149, 237, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(136, 228, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRecentTradesPage.showOnMapIndexAt(247, 238, 100, 200, 3));
    }
}
