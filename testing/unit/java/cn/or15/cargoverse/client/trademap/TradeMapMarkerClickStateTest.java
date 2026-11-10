package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TradeMapMarkerClickStateTest {
    private static final TradeMapSelectableMarker.Reference POINT = new TradeMapSelectableMarker.Reference(
        TradeMapSelectableMarker.Kind.TRADE_POINT, "port");

    @Test void firstClickSelectsAndSecondNearbyClickWithin250msNavigatesOnlyOnce() {
        var clicks = new TradeMapMarkerClickState();
        assertFalse(clicks.click(POINT, 100, 100, 1000));
        assertTrue(clicks.completesDoubleClick(POINT, 102, 101, 1200));
        assertTrue(clicks.click(POINT, 102, 101, 1200));
        assertFalse(clicks.click(POINT, 102, 101, 1300));
    }

    @Test void sameIdAcrossDifferentTypesAndDifferentMarkersDoNotCountAsDoubleClicks() {
        var clicks = new TradeMapMarkerClickState();
        var structure = new TradeMapSelectableMarker.Reference(TradeMapSelectableMarker.Kind.STRUCTURE, "port");
        var other = new TradeMapSelectableMarker.Reference(TradeMapSelectableMarker.Kind.TRADE_POINT, "other");
        assertFalse(clicks.click(POINT, 0, 0, 100));
        assertFalse(clicks.click(structure, 0, 0, 150));
        assertFalse(clicks.click(other, 0, 0, 200));
        assertFalse(clicks.click(POINT, 0, 0, 250));
    }

    @Test void expiredFarApartResetAndClockRollbackClicksDoNotNavigate() {
        var clicks = new TradeMapMarkerClickState();
        assertFalse(clicks.click(POINT, 0, 0, 1000));
        assertFalse(clicks.click(POINT, 0, 0, 1251));
        assertFalse(clicks.click(POINT, 5, 0, 1300));
        clicks.clear();
        assertFalse(clicks.click(POINT, 5, 0, 1350));
        assertFalse(clicks.click(POINT, 5, 0, 1000));
        assertTrue(clicks.click(POINT, 9, 0, 1250));
    }
}
