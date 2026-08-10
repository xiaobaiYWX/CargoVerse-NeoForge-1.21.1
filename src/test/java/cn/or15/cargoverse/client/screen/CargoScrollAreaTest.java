package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoScrollAreaTest {
    @Test
    void clampsAndHitTestsVisibleRows() {
        CargoScrollArea area = new CargoScrollArea(3);
        area.reset(8);
        area.setOffset(99);

        assertEquals(5, area.offset());
        assertEquals(5, area.indexAt(0, 10));
        assertEquals(7, area.indexAt(29, 10));
        assertEquals(-1, area.indexAt(30, 10));
    }

    @Test
    void wheelMovementReportsWhetherOffsetChanged() {
        CargoScrollArea area = new CargoScrollArea(3);
        area.reset(4);

        assertFalse(area.scroll(1.0D));
        assertTrue(area.scroll(-1.0D));
        assertEquals(1, area.offset());
        assertFalse(area.scroll(-1.0D));
    }
}
