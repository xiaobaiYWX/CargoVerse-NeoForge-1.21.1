package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstrumentPercentagesTest {
    @Test
    void normalizesNonFiniteAndOutOfRangeValues() {
        assertEquals(0.0D, InstrumentPercentages.normalize(Double.NaN));
        assertEquals(0.0D, InstrumentPercentages.normalize(Double.NEGATIVE_INFINITY));
        assertEquals(0.0D, InstrumentPercentages.normalize(-0.1D));
        assertEquals(0.4D, InstrumentPercentages.normalize(0.4D));
        assertEquals(1.0D, InstrumentPercentages.normalize(Double.POSITIVE_INFINITY));
        assertEquals(1.0D, InstrumentPercentages.normalize(1.1D));
    }

    @Test
    void fillsAnyPositiveSegmentCountUsingTheSameCeilingRule() {
        assertEquals(0, InstrumentPercentages.filledSegments(0.0D, 10));
        assertEquals(1, InstrumentPercentages.filledSegments(0.001D, 10));
        assertEquals(4, InstrumentPercentages.filledSegments(0.36D, 10));
        assertEquals(8, InstrumentPercentages.filledSegments(1.0D, 8));
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentPercentages.filledSegments(0.5D, 0));
    }
}
