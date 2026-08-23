package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapMarkerAssetsTest {
    @Test
    void prosperityLevelIsClampedToRegisteredArtwork() {
        assertEquals(TradeMapMarkerAssets.prosperity(0),
            TradeMapMarkerAssets.prosperity(-1));
        assertEquals(TradeMapMarkerAssets.prosperity(5),
            TradeMapMarkerAssets.prosperity(6));
    }

    @Test
    void prosperityArtworkMetadataMatchesCurrentResources() {
        int[] widths = {17, 26, 37, 35, 35, 64};
        int[] heights = {21, 33, 30, 30, 43, 44};
        for (int level = 0; level <= 5; level++) {
            TradeMapMarkerAssets.ProsperityIcon icon =
                TradeMapMarkerAssets.prosperity(level);
            assertEquals(widths[level], icon.width());
            assertEquals(heights[level], icon.height());
            assertEquals("cargoverse:textures/gui/prosperity/level_"
                + level + ".png", icon.texture().toString());
        }
    }
}
