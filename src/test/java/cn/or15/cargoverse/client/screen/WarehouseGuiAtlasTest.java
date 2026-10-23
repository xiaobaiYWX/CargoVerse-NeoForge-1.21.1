package cn.or15.cargoverse.client.screen;

import static org.junit.jupiter.api.Assertions.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static cn.or15.cargoverse.client.screen.WarehouseInventoryLayout.*;

class WarehouseGuiAtlasTest {
    @Test void atlasContainsEveryPanelButtonSlotArrowAndTabWithinItsBounds() throws Exception {
        try (var input = getClass().getResourceAsStream("/assets/cargoverse/textures/gui/player_trade_inventory.png")) {
            assertNotNull(input);
            var image = ImageIO.read(input);
            assertEquals(256, image.getWidth()); assertEquals(256, image.getHeight());
            int[][] sprites = {{0,0,256,208}, {0,208,40,48}, {40,208,18,18}, {58,208,18,18},
                {76,208,18,18}, {94,208,18,18}, {SCROLL_U,SCROLL_V,SCROLL_W,SCROLL_THUMB_H},
                {SALE_ARROW_U,208,7,9}, {PURCHASE_ARROW_U,208,7,9},
                {DISCONNECTED_U,STATUS_V,DISCONNECTED_W,STATUS_H}, {CONNECTED_U,STATUS_V,CONNECTED_W,STATUS_H},
                {TYPE_PANEL_U,TYPE_PANEL_V,TYPE_PANEL_W,TYPE_PANEL_H},
                {SALE_TAB_U,TAB_V,TAB_W,TAB_H}, {PURCHASE_TAB_U,TAB_V,TAB_W,TAB_H}};
            for (var rect : sprites) {
                assertTrue(rect[0] + rect[2] <= image.getWidth() && rect[1] + rect[3] <= image.getHeight());
                boolean visible = false;
                for (int y = rect[1]; y < rect[1] + rect[3]; y++)
                    for (int x = rect[0]; x < rect[0] + rect[2]; x++) visible |= (image.getRGB(x, y) >>> 24) != 0;
                assertTrue(visible, "Empty atlas region");
            }
            for (int i = 0; i < 10; i++) {
                assertTrue(WarehouseInventoryLayout.x(i) + WarehouseInventoryLayout.CELL_W < 241);
                assertTrue(WarehouseInventoryLayout.y(i) + WarehouseInventoryLayout.CELL_H < 168);
            }
        }
    }

    @Test void typeButtonsAndConnectionOverlaysStayInsideTheBottomPanel() {
        assertEquals(WIDTH, TYPE_PANEL_X + TYPE_PANEL_W);
        for (var type : cn.or15.cargoverse.playertrade.PlayerWarehouseType.values()) {
            int x = typeButtonX(type.ordinal());
            assertTrue(x >= TYPE_PANEL_X);
            assertTrue(x + 10 + CONNECTED_W <= WIDTH);
            assertTrue(TYPE_BUTTON_Y + 11 + STATUS_H <= HEIGHT);
        }
        assertTrue(typeButtonX(0) > 32 + TAB_W);
        assertEquals(java.util.List.of("solid", "liquid", "living", "gas"), java.util.Arrays.stream(
            cn.or15.cargoverse.playertrade.PlayerWarehouseType.values()).map(cn.or15.cargoverse.playertrade.PlayerWarehouseType::id).toList());
    }

    @Test void scrollbarAndTabsKeepTheirCompleteNativeBordersWithoutAdjacentSprites() throws Exception {
        try (var input = getClass().getResourceAsStream("/assets/cargoverse/textures/gui/player_trade_inventory.png")) {
            assertNotNull(input);
            var image = ImageIO.read(input);
            assertEquals(5, SCROLL_W); assertEquals(18, SCROLL_THUMB_H);
            int border = image.getRGB(SCROLL_U, SCROLL_V);
            for (int y = 0; y < SCROLL_THUMB_H; y++) {
                assertEquals(border, image.getRGB(SCROLL_U, SCROLL_V + y));
                assertEquals(border, image.getRGB(SCROLL_U + SCROLL_W - 1, SCROLL_V + y));
            }
            assertEquals(0, image.getRGB(SCROLL_U + SCROLL_W, SCROLL_V) >>> 24);
            assertEquals(26, TAB_W);
            assertEquals(SALE_TAB_U + TAB_W, PURCHASE_TAB_U);
            for (int start : new int[]{SALE_TAB_U, PURCHASE_TAB_U}) {
                assertEquals(border, image.getRGB(start, TAB_V));
                assertEquals(border, image.getRGB(start + TAB_W - 1, TAB_V));
            }
            assertEquals(0, image.getRGB(PURCHASE_TAB_U + TAB_W, TAB_V) >>> 24);
        }
    }

    @Test void scrollDrawingAndDragMappingAgreeAtBothEndsAndForEveryRow() {
        for (int count : new int[]{0, 1, 10, 11, 35, 512}) {
            int maximum = maxScrollRow(count);
            assertEquals(0, scrollRowAt(SCROLL_Y, count));
            assertEquals(maximum, scrollRowAt(SCROLL_Y + SCROLL_H, count));
            assertEquals(0, scrollThumbOffset(0, count));
            assertEquals(maximum == 0 ? 0 : SCROLL_H - SCROLL_THUMB_H, scrollThumbOffset(maximum, count));
            for (int row = 0; row <= maximum; row++) {
                double center = SCROLL_Y + row * (SCROLL_H - SCROLL_THUMB_H) / (double)Math.max(1, maximum)
                    + SCROLL_THUMB_H / 2.0;
                assertEquals(row, scrollRowAt(center, count));
            }
        }
        assertEquals(24, SEARCH_Y);
        assertEquals(23, PRICE_X);
        assertEquals(134, PRICE_X + PRICE_W);
        assertEquals(0xFFFFFF, PlayerTradeInventoryScreen.INPUT_TEXT_COLOR);
    }
}
