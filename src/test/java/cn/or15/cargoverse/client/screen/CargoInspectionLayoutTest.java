package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.cargo.CargoInspectionLayout;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionLayoutTest {
    @Test void requiredRowsAreComposedWithoutAnEmptySecondSlot() {
        var empty=CargoInspectionLayout.fit(640,480,0);
        var one=CargoInspectionLayout.fit(640,480,1);
        var two=CargoInspectionLayout.fit(640,480,2);
        assertEquals(0,empty.readingsHeight());assertEquals(108,empty.actionY());
        assertEquals(22,one.readingsHeight());assertEquals(130,one.actionY());
        assertEquals(38,two.readingsHeight());assertEquals(146,two.actionY());
        assertEquals(0,two.maxScroll());
    }
    @Test void overflowRetainsTheButtonAndEveryRowRemainsReachable() {
        var layout=CargoInspectionLayout.fit(320,240,32);
        assertTrue(layout.visibleRows()>0&&layout.visibleRows()<32);
        assertTrue(layout.y()>=0);
        assertTrue(layout.y()+layout.actionY()+21<=240);
        assertEquals(32,layout.visibleRows()+layout.maxScroll());
    }
    @Test void collapsedAndExpandedButtonsUseTheirDrawnBounds() {
        for(int count:new int[]{0,1,2,8,32}) {
            var layout=CargoInspectionLayout.fit(640,480,count);
            double x=layout.x()+CargoInspectionLayout.CLEAR_X,y=layout.y()+layout.clearButtonY();
            assertTrue(layout.clearContains(x,y));
            assertTrue(layout.clearContains(x+45.9,y+15.9));
            assertFalse(layout.clearContains(x-0.1,y));
            assertFalse(layout.clearContains(x+46,y));assertFalse(layout.clearContains(x,y+16));
        }
    }
}
