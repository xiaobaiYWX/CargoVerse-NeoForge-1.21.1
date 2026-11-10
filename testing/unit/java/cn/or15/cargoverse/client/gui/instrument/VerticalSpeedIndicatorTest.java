package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VerticalSpeedIndicatorTest {
    @Test
    void signedSpeedUsesRightSemicircleAndReadoutHasItsOwnLimit() {
        assertEquals(90, VerticalSpeedIndicator.pointerDegrees(0));
        assertEquals(45, VerticalSpeedIndicator.pointerDegrees(25));
        assertEquals(135, VerticalSpeedIndicator.pointerDegrees(-25));
        assertEquals(0, VerticalSpeedIndicator.pointerDegrees(50));
        assertEquals(180, VerticalSpeedIndicator.pointerDegrees(-50));
        assertEquals(0, VerticalSpeedIndicator.pointerDegrees(75));
        assertEquals(180, VerticalSpeedIndicator.pointerDegrees(-120));
        assertEquals("00", VerticalSpeedIndicator.format(0));
        assertEquals("08", VerticalSpeedIndicator.format(-7.6D));
        assertEquals("75", VerticalSpeedIndicator.format(75));
        assertEquals("99", VerticalSpeedIndicator.format(-120));
        assertEquals("99", VerticalSpeedIndicator.format(Double.MAX_VALUE));
        assertEquals("--", VerticalSpeedIndicator.format(Double.NaN));
        assertTrue(Double.isNaN(VerticalSpeedIndicator.pointerDegrees(Double.POSITIVE_INFINITY)));
    }

    @Test
    void reversalInterpolatesThroughZeroAndMissingDataRestartsAtTheNewValue() {
        var state = new VerticalSpeedIndicator().createAnimationState();
        long duration = VerticalSpeedIndicator.TRANSITION_NANOS;
        assertEquals(50, state.pointerSpeedAt(120, 0));
        assertEquals(50, state.pointerSpeedAt(-120, 0));
        assertEquals(0, state.pointerSpeedAt(-120, duration / 2));
        assertEquals(-50, state.pointerSpeedAt(-120, duration));
        assertTrue(Double.isNaN(state.pointerSpeedAt(Double.NaN, duration)));
        assertEquals(10, state.pointerSpeedAt(10, duration));
    }
}
