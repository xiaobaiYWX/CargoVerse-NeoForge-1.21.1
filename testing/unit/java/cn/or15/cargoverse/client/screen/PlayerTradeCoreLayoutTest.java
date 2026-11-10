package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.client.screen.PlayerTradeCoreLayout.*;

class PlayerTradeCoreLayoutTest {
    @Test void labelWidthsFollowNamesAndNeverCollideWithScrollbar() {
        assertTrue(labelMiddleWidth(10)<labelMiddleWidth(60));
        for(int width:new int[]{0,10,60,1000}) {
            assertTrue(LIST_X+31+labelMiddleWidth(width)<SCROLL_X);
        }
        assertTrue(LIST_Y+VISIBLE_ROWS*ROW_H<=170);
        assertTrue(DEREGISTER_X+TAB_W<=REGISTER_X);
    }
    @Test void scrollbarCanReachEveryManagerIncludingTheLastOne() {
        for(int count:new int[]{0,1,6,7,64}) {
            int max=maxScroll(count);
            assertEquals(max,scrollAt(SCROLL_Y+SCROLL_H,count));
            for(int row=0;row<=max;row++) {
                double center=SCROLL_Y+row*(SCROLL_H-THUMB_H)/(double)Math.max(1,max)+THUMB_H/2.0;
                assertEquals(row,scrollAt(center,count));
            }
        }
    }
}
