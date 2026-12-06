package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapMarkerScaleTest {
    @Test
    void remainsFixedAtAndAboveOverviewThreshold() {
        assertEquals(1.0D, TradeMapMarkerIconRenderer.screenScale(1.0D));
        assertEquals(1.0D, TradeMapMarkerIconRenderer.screenScale(0.4D));
    }

    @Test
    void shrinksContinuouslyBelowThresholdWithoutReachingZeroAtMapMinimum() {
        assertEquals(0.5D, TradeMapMarkerIconRenderer.screenScale(0.2D));
        assertEquals(0.3125D, TradeMapMarkerIconRenderer.screenScale(0.125D));
    }

    @Test
    void informationPanelIsHalfSizedAndUsesTheMarkerScaleRule() {
        assertEquals(0.5D, TradeMapMarkerLayer.markerInfoPanelScale(1.0D));
        assertEquals(0.5D, TradeMapMarkerLayer.markerInfoPanelScale(0.4D));
        assertEquals(0.25D, TradeMapMarkerLayer.markerInfoPanelScale(0.2D));
        assertEquals(0.15625D, TradeMapMarkerLayer.markerInfoPanelScale(0.125D));
    }
}
