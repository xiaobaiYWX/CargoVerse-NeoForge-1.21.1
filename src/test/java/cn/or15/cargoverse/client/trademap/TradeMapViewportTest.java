package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapViewportTest {
    @Test
    void sharesOneTransformForTilesMarkersAndInputBounds() {
        TradeMapViewport viewport = TradeMapViewport.create(
            10, 20, 410, 220, 512.0D, -256.0D, 0.5D);

        assertEquals(210, viewport.worldToScreenX(512.0D));
        assertEquals(120, viewport.worldToScreenZ(-256.0D));
        assertEquals(128, viewport.tileScreenPixels());
        assertTrue(viewport.contains(10, 20));
        assertTrue(viewport.contains(409, 219));
        assertFalse(viewport.contains(410, 220));
        assertEquals(112.0D, viewport.minWorldX());
        assertEquals(912.0D, viewport.maxWorldX());
        assertEquals(-456.0D, viewport.minWorldZ());
        assertEquals(-56.0D, viewport.maxWorldZ());
    }
}
