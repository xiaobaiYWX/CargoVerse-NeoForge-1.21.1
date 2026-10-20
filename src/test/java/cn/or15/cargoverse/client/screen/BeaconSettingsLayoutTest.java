package cn.or15.cargoverse.client.screen;

import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static cn.or15.cargoverse.menu.BeaconSettingsLayout.*;

class BeaconSettingsLayoutTest {
    @Test void suppliedAtlasHasCompletePanelAndBothNativeButtons() throws Exception {
        try(var input=getClass().getResourceAsStream("/assets/cargoverse/textures/gui/player_trade_beacon.png")) {
            assertNotNull(input);
            var image=ImageIO.read(input);
            assertEquals(256,image.getWidth()); assertEquals(256,image.getHeight());
            assertEquals(174,PANEL_WIDTH); assertEquals(78,PANEL_HEIGHT);
            for(int[] r:new int[][]{{0,0,174,78},{0,78,18,18},{18,78,18,18}}) {
                boolean visible=false;
                for(int y=r[1];y<r[1]+r[3];y++) for(int x=r[0];x<r[0]+r[2];x++)
                    visible |= (image.getRGB(x,y)>>>24)!=0;
                assertTrue(visible);
            }
        }
    }
    @Test void realInventorySlotsAlignWithVanillaTextureAndDoNotOverlapCustomControls() {
        assertEquals(INVENTORY_BG_Y+14,INVENTORY_Y);
        assertEquals(INVENTORY_BG_Y+72,HOTBAR_Y);
        assertEquals(INVENTORY_BG_Y+96,HEIGHT);
        assertTrue(HOTBAR_Y+16<HEIGHT);
        assertTrue(8+8*18+16<WIDTH);
        assertTrue(PANEL_HEIGHT<=INVENTORY_BG_Y);
        assertTrue(COMPASS_X+16<BIND_X);
        assertTrue(BIND_X+BUTTON_SIZE<SAVE_X);
        assertTrue(SAVE_X+BUTTON_SIZE<=PANEL_X+PANEL_WIDTH);
        assertTrue(NAME_Y>=23 && NAME_Y+9<39);
    }
}
