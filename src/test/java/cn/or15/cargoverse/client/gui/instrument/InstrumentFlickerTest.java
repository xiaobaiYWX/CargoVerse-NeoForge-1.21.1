package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentFlickerTest {
    @Test
    void baseBrightnessScalesRgbWithoutChangingAlphaOrFlickerPhase() {
        long now = 33_333_333L;
        int full = InstrumentFlicker.color(0xFFCDCCAB, now);
        int half = InstrumentFlicker.color(0xFFCDCCAB, now, 0.5D);

        assertEquals(0xFF, full >>> 24);
        assertEquals(0xFF, half >>> 24);
        assertTrue(((half >>> 16) & 0xFF) < ((full >>> 16) & 0xFF));
        assertTrue(((half >>> 8) & 0xFF) < ((full >>> 8) & 0xFF));
        assertTrue((half & 0xFF) < (full & 0xFF));
    }

    @Test
    void baseBrightnessMustBeNormalized() {
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentFlicker.color(0xFFFFFFFF, 0L, -0.01D));
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentFlicker.color(0xFFFFFFFF, 0L, 1.01D));
    }
}
