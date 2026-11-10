package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapMarkerAssetsTest {
    @Test void destinationBadgeSitsLeftOfTheIconAndCentersVertically() {
        var layout = TradeMapMarkerAssets.navigationBadgeLayout(-27, -64);
        assertTrue(layout.left() + TradeMapMarkerAssets.DESTINATION_BADGE_SIZE < -27);
        assertEquals(-64, layout.top() + TradeMapMarkerAssets.DESTINATION_BADGE_SIZE / 2);
    }

    @Test
    void prosperityLevelIsClampedToRegisteredArtwork() {
        assertEquals(TradeMapMarkerAssets.prosperity(0),
            TradeMapMarkerAssets.prosperity(-1));
        assertEquals(TradeMapMarkerAssets.prosperity(5),
            TradeMapMarkerAssets.prosperity(6));
    }

}
