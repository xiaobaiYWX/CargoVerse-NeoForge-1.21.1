package cn.or15.cargoverse.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MassTrimBlockColorsTest {
    @Test void coreBrightnessIncreasesAtEveryPowerWithoutChangingItsHueOrOpacity() {
        assertEquals(0xFF1A1A1A, MassTrimBlockColors.coreColor(0));
        assertEquals(0xFFFFFFFF, MassTrimBlockColors.coreColor(15));
        int previous = -1;
        for (int power = 0; power <= 15; power++) {
            int color = MassTrimBlockColors.coreColor(power);
            int brightness = color & 0xFF;
            assertEquals(255, color >>> 24);
            assertEquals(brightness, color >> 16 & 0xFF);
            assertEquals(brightness, color >> 8 & 0xFF);
            assertTrue(brightness > previous);
            previous = brightness;
        }
    }

    @Test void invalidPowerValuesClampToTheExportedEndpoints() {
        assertEquals(MassTrimBlockColors.coreColor(0), MassTrimBlockColors.coreColor(-1));
        assertEquals(MassTrimBlockColors.coreColor(15), MassTrimBlockColors.coreColor(16));
    }
}
