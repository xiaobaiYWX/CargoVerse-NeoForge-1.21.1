package cn.or15.cargoverse.worldui.button;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiButtonPressCurveTest {
    private static final WorldUiButtonAnimationSpec ANIMATION =
        new WorldUiButtonAnimationSpec(0.04D, 0.08D, 1.0D);

    @Test
    void curvePressesToPeakThenReturnsToRest() {
        assertEquals(0.0D, WorldUiButtonPressCurve.progress(0.0D, ANIMATION));
        double pressing = WorldUiButtonPressCurve.progress(0.02D, ANIMATION);
        assertTrue(pressing > 0.0D && pressing < 1.0D);
        assertEquals(1.0D,
            WorldUiButtonPressCurve.progress(0.04D, ANIMATION));
        double releasing = WorldUiButtonPressCurve.progress(0.08D, ANIMATION);
        assertTrue(releasing > 0.0D && releasing < 1.0D);
        assertEquals(0.0D,
            WorldUiButtonPressCurve.progress(0.12D, ANIMATION));
    }

    @Test
    void nonFiniteOrExpiredTimeNeverLeaksProgress() {
        assertEquals(0.0D,
            WorldUiButtonPressCurve.progress(Double.NaN, ANIMATION));
        assertEquals(0.0D,
            WorldUiButtonPressCurve.progress(Double.POSITIVE_INFINITY, ANIMATION));
        assertEquals(0.0D,
            WorldUiButtonPressCurve.progress(10.0D, ANIMATION));
    }
}
