package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
}
