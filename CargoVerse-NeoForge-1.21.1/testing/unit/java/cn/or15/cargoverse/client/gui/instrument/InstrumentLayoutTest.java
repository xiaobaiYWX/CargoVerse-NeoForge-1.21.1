package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InstrumentLayoutTest {
    @Test
    void aspectFitCentersUnusedCanvasSpace() {
        InstrumentLayout layout = InstrumentLayout.fit(
            10.0D, 20.0D, 200.0D, 100.0D, 100.0D, 100.0D);

        assertEquals(60.0D, layout.x());
        assertEquals(20.0D, layout.y());
        assertEquals(1.0D, layout.scale());
    }

    @Test
    void leftFitOnlyCentersUnusedSpaceVertically() {
        InstrumentLayout layout = InstrumentLayout.fitLeft(
            10.0D, 20.0D, 100.0D, 100.0D, 100.0D, 50.0D);

        assertEquals(10.0D, layout.x());
        assertEquals(45.0D, layout.y());
        assertEquals(1.0D, layout.scale());
    }

    @Test
    void sourceBoundsUseTheSameScaleAndOrigin() {
        InstrumentLayout layout = InstrumentLayout.fit(
            0.0D, 0.0D, 200.0D, 100.0D, 100.0D, 50.0D);

        assertEquals(new SurfaceRect(20.0D, 10.0D, 40.0D, 20.0D),
            layout.bounds(10.0D, 5.0D, 20.0D, 10.0D));
    }

    @Test
    void rejectsInvalidNativeSize() {
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentLayout.fit(0, 0, 10, 10, 0, 10));
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentLayout.fit(0, 0, 10, 10, 10, -1));
    }

    @Test
    void warehouseQuantityScaleCannotTurnZeroHorizontalPaddingNegative() {
        // 294 * (160 / 294) is 160.00000000000003 in binary floating point.
        InstrumentLayout layout = InstrumentLayout.fit(0, 0, 160, 32, 294, 41);

        assertEquals(0.0D, layout.x());
        assertDoesNotThrow(() -> layout.bounds(0, 0, 14, 41));
    }

    @Test
    void bothCenteredAndLeftFitsClampVerticalRoundoff() {
        for (InstrumentLayout layout : new InstrumentLayout[]{
            InstrumentLayout.fit(0, 0, 32, 160, 41, 294),
            InstrumentLayout.fitLeft(0, 0, 32, 160, 41, 294)}) {
            assertEquals(0.0D, layout.y());
            assertDoesNotThrow(() -> layout.bounds(0, 0, 41, 14));
        }
    }

    @Test
    void fractionalOriginsAndScalesRemainPreciseAndInvalidOriginsStillFail() {
        InstrumentLayout layout = InstrumentLayout.fit(0.25D, 0.5D, 2.5D, 5, 10, 20);
        assertEquals(new SurfaceRect(0.5D, 1.0D, 0.75D, 1.0D), layout.bounds(1, 2, 3, 4));
        InstrumentLayout invalid = InstrumentLayout.fit(-1, 0, 20, 20, 20, 20);
        assertThrows(IllegalArgumentException.class, () -> invalid.bounds(0, 0, 20, 20));
    }
}
