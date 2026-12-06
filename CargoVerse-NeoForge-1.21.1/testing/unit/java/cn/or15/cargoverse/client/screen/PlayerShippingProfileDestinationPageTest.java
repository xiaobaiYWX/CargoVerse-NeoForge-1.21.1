package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static cn.or15.cargoverse.client.screen.PlayerShippingProfileDestinationPage.Action.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PlayerShippingProfileDestinationPageTest {
    @Test
    void buttonsUseRightPageOriginAndStayInsideTheBottomRightCorner() {
        int bookLeft = 100;
        int bookTop = 200;
        var page = PlayerShippingProfileLayout.RIGHT_PAGE;
        for (int x = 0; x < page.width(); x++) {
            for (int y = 0; y < page.height(); y++) {
                var expected = x >= 97 && x < 108 && y >= 185 && y < 198 ? CLEAR
                    : x >= 114 && x < 128 && y >= 186 && y < 198 ? SHOW_ON_MAP : NONE;
                assertEquals(expected, PlayerShippingProfileDestinationPage.actionAt(
                    page.screenX(bookLeft, x), page.screenY(bookTop, y), bookLeft, bookTop));
            }
        }
    }

    @Test
    void gapsOutsideEdgesAndLeftPageDoNotActivateButtons() {
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(278.9, 204, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(293, 204, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(297, 203.9, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(297, 218, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(311, 204, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(132, 204, 0, 0));
        assertEquals(NONE, PlayerShippingProfileDestinationPage.actionAt(279.5, 205.5, 0, 0));
        assertEquals(CLEAR, PlayerShippingProfileDestinationPage.actionAt(280.5, 205.5, 0, 0));
        assertEquals(SHOW_ON_MAP, PlayerShippingProfileDestinationPage.actionAt(310.9, 217.9, 0, 0));
    }
}
