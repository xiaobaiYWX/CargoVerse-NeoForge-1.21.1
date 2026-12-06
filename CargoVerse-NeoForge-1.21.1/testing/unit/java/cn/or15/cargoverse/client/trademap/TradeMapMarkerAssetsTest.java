package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.client.gui.ProsperityArtwork;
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
        assertEquals(ProsperityArtwork.level(0), ProsperityArtwork.level(-1));
        assertEquals(ProsperityArtwork.level(5), ProsperityArtwork.level(6));
    }

}
