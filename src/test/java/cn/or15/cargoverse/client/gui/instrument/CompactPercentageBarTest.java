package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompactPercentageBarTest {
    @Test
    void normalizedInputDrivesTenSegmentsAndFullPercentageRange() {
        assertEquals(0.0D, CompactPercentageBar.normalize(Double.NaN));
        assertEquals(0.0D, CompactPercentageBar.normalize(-1.0D));
        assertEquals(0.36D, CompactPercentageBar.normalize(0.36D));
        assertEquals(1.0D, CompactPercentageBar.normalize(2.0D));
        assertEquals(0, CompactPercentageBar.percentage(0.0D));
        assertEquals(36, CompactPercentageBar.percentage(0.36D));
        assertEquals(100, CompactPercentageBar.percentage(1.0D));
        assertEquals(0, CompactPercentageBar.filledSegments(0.0D));
        assertEquals(1, CompactPercentageBar.filledSegments(0.001D));
        assertEquals(5, CompactPercentageBar.filledSegments(0.5D));
        assertEquals(10, CompactPercentageBar.filledSegments(1.0D));
        assertEquals(0, CompactPercentageBar.readoutPercentage(0.0D));
        assertEquals(36, CompactPercentageBar.readoutPercentage(0.36D));
        assertEquals(99, CompactPercentageBar.readoutPercentage(1.0D));
    }

    @Test
    void readoutFlickerIsSubtleAndKeepsAlpha() {
        int source = 0xFFFF7043;
        int first = CompactPercentageBar.flickerColor(source, 0L);
        int second = CompactPercentageBar.flickerColor(source, 33_333_333L);

        assertNotEquals(first, second);
        assertEquals(0xFF, first >>> 24);
        assertTrue(((first >>> 16) & 0xFF) >= 224);
        assertTrue(((first >>> 8) & 0xFF) >= 99);
        assertTrue((first & 0xFF) >= 59);
    }
}
