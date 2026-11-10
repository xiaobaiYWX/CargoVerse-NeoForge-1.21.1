package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DeltaIndicatorTest {
    @Test
    void normalizedInputMapsAcrossTheSemicircle() {
        assertEquals(-1.0D, DeltaIndicator.normalize(-2.0D));
        assertEquals(0.0D, DeltaIndicator.normalize(Double.NaN));
        assertEquals(0.25D, DeltaIndicator.normalize(0.25D));
        assertEquals(1.0D, DeltaIndicator.normalize(2.0D));
        assertEquals(-90.0D, DeltaIndicator.pointerDegrees(-1.0D));
        assertEquals(0.0D, DeltaIndicator.pointerDegrees(0.0D));
        assertEquals(90.0D, DeltaIndicator.pointerDegrees(1.0D));
    }

    @Test
    void signValueAndCallerProvidedUnitAllOccupyFlapSlots() {
        DeltaIndicator indicator = new DeltaIndicator(2, 1);
        assertEquals(4, indicator.slotCount());
        assertEquals("+12%", indicator.formatDisplay(12L, "%"));
        assertEquals("-07t", indicator.formatDisplay(-7L, "t"));
        assertEquals("+00 ", indicator.formatDisplay(0L, null));
        assertEquals("+34A", indicator.formatDisplay(1234L, "AB"));
    }

    @Test
    void supportsMultipleUnitSlotsAndTheMinimumLongValue() {
        DeltaIndicator indicator = new DeltaIndicator(3, 2);
        assertEquals("-808kg", indicator.formatDisplay(Long.MIN_VALUE, "kg"));
        assertEquals(51 + 6 * 14 + 14, indicator.nativeWidth());
    }

    @Test
    void statusMessageUsesTheSameAnimatedFlapRow() {
        DeltaIndicator indicator = new DeltaIndicator(3, 0);
        assertEquals("ERRO", indicator.formatMessage("ERRO"));
        assertEquals("LONG", indicator.formatMessage("LONGER"));
        assertEquals(" OK ", indicator.formatMessage("OK"));
    }

    @Test
    void validatesComposableSlotCounts() {
        assertThrows(IllegalArgumentException.class,
            () -> new DeltaIndicator(0, 1));
        assertThrows(IllegalArgumentException.class,
            () -> new DeltaIndicator(2, -1));
    }
}
