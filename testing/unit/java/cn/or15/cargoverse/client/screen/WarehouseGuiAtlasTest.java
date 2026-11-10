package cn.or15.cargoverse.client.screen;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static cn.or15.cargoverse.client.screen.WarehouseInventoryLayout.*;

class WarehouseGuiAtlasTest {
    @Test void typeButtonsAndConnectionOverlaysStayInsideTheBottomPanel() {
        assertEquals(WIDTH, TYPE_PANEL_X + TYPE_PANEL_W);
        for (var type : cn.or15.cargoverse.playertrade.PlayerWarehouseType.values()) {
            int x = typeButtonX(type.ordinal());
            assertTrue(x >= TYPE_PANEL_X);
            assertTrue(x + 10 + CONNECTED_W <= WIDTH);
            assertTrue(TYPE_BUTTON_Y + 11 + STATUS_H <= HEIGHT);
        }
        assertTrue(typeButtonX(0) > 32 + TAB_W);
        assertEquals(java.util.List.of("solid", "liquid", "living"), java.util.Arrays.stream(
            cn.or15.cargoverse.playertrade.PlayerWarehouseType.values()).map(cn.or15.cargoverse.playertrade.PlayerWarehouseType::id).toList());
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
    }
}
