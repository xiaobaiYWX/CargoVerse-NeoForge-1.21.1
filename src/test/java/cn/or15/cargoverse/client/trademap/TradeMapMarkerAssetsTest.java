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

    @Test void updatedPlayerAndDestinationPngDimensionsMatchMetadata() throws Exception {
        var root = cn.or15.cargoverse.test.CargoVerseTestKit.projectRoot();
        var player = cn.or15.cargoverse.trademap.marker.TradeMapMarkerIconSets.get(
            cn.or15.cargoverse.trademap.marker.TradeMapMarkerIconSets.PLAYER);
        var image = javax.imageio.ImageIO.read(root.resolve(
            "src/main/resources/assets/cargoverse/textures/gui/trade_map/markers/player.png").toFile());
        assertEquals(26, player.width());
        assertEquals(52, player.height());
        assertEquals(player.width(), image.getWidth());
        assertEquals(player.height(), image.getHeight());
        image = javax.imageio.ImageIO.read(root.resolve(
            "src/main/resources/assets/cargoverse/textures/gui/trade_map/markers/navigation_target.png").toFile());
        assertEquals(38, image.getWidth());
        assertEquals(38, image.getHeight());
    }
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
