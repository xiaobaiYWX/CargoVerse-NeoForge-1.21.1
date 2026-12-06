package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.cargo.CargoInspectionAtlas.Part;
import cn.or15.cargoverse.client.gui.cargo.CargoInspectionLayout;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionLayoutTest {
    @Test void overflowRetainsTheButtonAndEveryRowRemainsReachable() {
        var layout=CargoInspectionLayout.fit(320,240,32);
        assertEquals(3,layout.visibleRows());
        assertEquals(3,CargoInspectionLayout.fit(640,480,32).visibleRows());
        assertEquals(2,CargoInspectionLayout.fit(640,480,2).visibleRows());
        assertTrue(layout.y()>=0);
        assertTrue(layout.y()+Part.MAIN.height()<=240);
        assertEquals(32,layout.visibleRows()+layout.maxScroll());
    }
    @Test void clearButtonRemainsAlignedWithTheFixedBackgroundAtEveryRowCount() {
        var empty=CargoInspectionLayout.fit(640,480,0);
        for(int count:new int[]{0,1,2,8,32}) {
            var layout=CargoInspectionLayout.fit(640,480,count);
            assertEquals(empty.x(),layout.x());assertEquals(empty.y(),layout.y());
            double x=layout.x()+146,y=layout.y()+165;
            assertTrue(layout.clearContains(x,y));
            assertTrue(layout.clearContains(x+45.9,y+15.9));
            assertFalse(layout.clearContains(x-0.1,y));
            assertFalse(layout.clearContains(x+46,y));assertFalse(layout.clearContains(x,y+16));
        }
    }
}
