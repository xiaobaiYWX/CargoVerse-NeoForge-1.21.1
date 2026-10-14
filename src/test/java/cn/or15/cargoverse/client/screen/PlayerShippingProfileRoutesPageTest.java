package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerShippingProfileRoutesPageTest {
    @Test
    void eachButtonUsesItsOwnRowAndBookOrigin() {
        assertEquals(0, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 228, 100, 200, 3));
        assertEquals(1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 294, 100, 200, 3));
        assertEquals(2, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 360, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(148, 228, 100, 200, 3));
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 238, 100, 200, 3));
    }

    @Test
    void emptySlotsAndCargoArtworkAreNotButtons() {
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 228, 100, 200, 0));
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 294, 100, 200, 1));
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(136, 360, 100, 200, 2));
        assertEquals(-1, PlayerShippingProfileRoutesPage.showOnMapIndexAt(149, 237, 100, 200, 3));
    }
}
