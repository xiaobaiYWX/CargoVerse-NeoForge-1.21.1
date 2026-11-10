package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.client.gui.cargo.CargoInspectionLayout;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionLayoutTest {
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
            assertTrue(layout.clearContains(x+CargoInspectionLayout.CLEAR_WIDTH-.1,y+CargoInspectionLayout.CLEAR_HEIGHT-.1));
            assertFalse(layout.clearContains(x-0.1,y));
            assertFalse(layout.clearContains(x+CargoInspectionLayout.CLEAR_WIDTH,y));assertFalse(layout.clearContains(x,y+CargoInspectionLayout.CLEAR_HEIGHT));
        }
    }
}
