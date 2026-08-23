package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapTableOverlayRendererTest {
    @Test
    void cullsMarkersOutsideMapAndRetainsSmallEdgeMargin() {
        assertTrue(TradeMapTableOverlayRenderer.insideMapBounds(
            100.0D, 200.0D, 100.0D, 200.0D, 1000.0D, 0.1D));
        assertTrue(TradeMapTableOverlayRenderer.insideMapBounds(
            50.0D, 1150.0D, 100.0D, 200.0D, 1000.0D, 0.1D));
        assertFalse(TradeMapTableOverlayRenderer.insideMapBounds(
            -1.0D, 200.0D, 100.0D, 200.0D, 1000.0D, 0.1D));
        assertFalse(TradeMapTableOverlayRenderer.insideMapBounds(
            100.0D, 1301.0D, 100.0D, 200.0D, 1000.0D, 0.1D));
    }

    @Test
    void rejectsDegenerateMapSpan() {
        assertFalse(TradeMapTableOverlayRenderer.insideMapBounds(
            0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.1D));
    }
}
