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
            assertTrue(x + 10 + StationBindingArtwork.PLAYER_CHECK.width() <= WIDTH);
            assertTrue(TYPE_BUTTON_Y + 11 + StationBindingArtwork.PLAYER_CHECK.height() <= HEIGHT);
        }
        assertTrue(typeButtonX(0) > 64);
        assertEquals(java.util.List.of("solid", "liquid", "living"), java.util.Arrays.stream(
            cn.or15.cargoverse.playertrade.PlayerWarehouseType.values()).map(cn.or15.cargoverse.playertrade.PlayerWarehouseType::id).toList());
    }

    @Test void stationListScrollAndHitBoundsCoverNineVisibleRows() {
        assertEquals(0, maxStationScroll(0));
        assertEquals(0, maxStationScroll(9));
        assertEquals(1, maxStationScroll(10));
        assertEquals(119, maxStationScroll(128));
        assertTrue(overStations(STATIONS_X, STATIONS_Y));
        assertFalse(overStations(TOTAL_WIDTH, STATIONS_Y));
        assertFalse(overStations(STATIONS_X, STATIONS_Y + STATION_STEP * VISIBLE_STATIONS));
        assertTrue(STATIONS_Y + STATION_STEP * (VISIBLE_STATIONS - 1) + STATION_H <= HEIGHT);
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
