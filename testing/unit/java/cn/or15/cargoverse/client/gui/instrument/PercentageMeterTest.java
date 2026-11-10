package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PercentageMeterTest {
    @Test
    void normalizedInputIsClampedAndConvertedToThreeDigitPercentage() {
        assertEquals(0.0D, PercentageMeter.normalize(Double.NaN));
        assertEquals(0.0D, PercentageMeter.normalize(Double.NEGATIVE_INFINITY));
        assertEquals(0.0D, PercentageMeter.normalize(-0.25D));
        assertEquals(0.36D, PercentageMeter.normalize(0.36D));
        assertEquals(1.0D, PercentageMeter.normalize(Double.POSITIVE_INFINITY));
        assertEquals(1.0D, PercentageMeter.normalize(1.25D));

        assertEquals(0, PercentageMeter.percentage(-1.0D));
        assertEquals(36, PercentageMeter.percentage(0.36D));
        assertEquals(100, PercentageMeter.percentage(2.0D));
    }

    @Test
    void verticalSegmentsFillFromTheFirstNonZeroDecile() {
        assertEquals(0, PercentageMeter.filledSegments(0.0D));
        assertEquals(1, PercentageMeter.filledSegments(0.001D));
        assertEquals(1, PercentageMeter.filledSegments(0.1D));
        assertEquals(4, PercentageMeter.filledSegments(0.36D));
        assertEquals(10, PercentageMeter.filledSegments(1.0D));
    }
}
