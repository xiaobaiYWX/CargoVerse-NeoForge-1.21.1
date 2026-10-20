package cn.or15.cargoverse.client.screen;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.client.screen.PlayerTradeCoreLayout.*;

class PlayerTradeCoreLayoutTest {
    @Test void nativeAtlasHasCompleteTabsButtonsAndStitchableManagerLabels() throws Exception {
        try (var stream = getClass().getResourceAsStream("/assets/cargoverse/textures/gui/player_trade_core.png")) {
            assertNotNull(stream);
            var image = ImageIO.read(stream);
            assertEquals(WIDTH,image.getWidth()); assertEquals(HEIGHT,image.getHeight());
            for (int[] r : new int[][]{{8,206,26,31},{35,206,26,31},{61,206,18,18},
                {80,206,15,18},{96,206,1,18},{98,206,16,18},{115,206,5,18}}) {
                assertTrue(r[0]+r[2]<=WIDTH && r[1]+r[3]<=HEIGHT);
                boolean visible=false;
                for(int y=r[1];y<r[1]+r[3];y++) for(int x=r[0];x<r[0]+r[2];x++)
                    visible |= (image.getRGB(x,y)>>>24)!=0;
                assertTrue(visible);
            }
            assertEquals(0,image.getRGB(95,210)>>>24);
            assertEquals(0,image.getRGB(97,210)>>>24);
            assertEquals(0,image.getRGB(114,210)>>>24);
        }
    }
    @Test void labelWidthsFollowNamesAndNeverCollideWithScrollbar() {
        assertTrue(labelMiddleWidth(10)<labelMiddleWidth(60));
        for(int width:new int[]{0,10,60,1000}) {
            assertTrue(LIST_X+31+labelMiddleWidth(width)<SCROLL_X);
        }
        assertTrue(LIST_Y+VISIBLE_ROWS*ROW_H<=170);
        assertTrue(DEREGISTER_X+TAB_W<=REGISTER_X);
    }
    @Test void textIsCenteredAndHoldMaskFillsDownwardWithoutBecomingOpaque() {
        assertEquals(0xCDBCA8, MANAGER_TEXT_COLOR);
        assertEquals(5, NAME_TEXT_Y);
        assertEquals(25, OWNER_TEXT_Y);
        assertEquals(173, PLAYER_TEXT_Y);
        assertEquals(0, holdMaskHeight(0));
        assertEquals(0, holdMaskHeight(-1));
        assertEquals(TAB_H, holdMaskHeight(1));
        assertEquals(TAB_H, holdMaskHeight(2));
        assertEquals(16, holdMaskHeight(.5F));
        int last = 0;
        for (int i = 0; i <= 100; i++) {
            int height = holdMaskHeight(i / 100F);
            assertTrue(height >= last && height <= TAB_H);
            last = height;
        }
        int alpha = HOLD_MASK_COLOR >>> 24;
        assertTrue(alpha > 0 && alpha < 255);
        assertTrue((HOLD_MASK_COLOR >> 8 & 255) > (HOLD_MASK_COLOR >> 16 & 255));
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
