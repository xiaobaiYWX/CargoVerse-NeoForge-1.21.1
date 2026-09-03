package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HolographicProjectionTest {
    @Test
    void settingsRequireFinitePositiveScaleAndNonNegativeHeight() {
        assertDoesNotThrow(() -> new HolographicProjection.Settings(
            0.04F, 0.10D, 90.0F));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.0F, 0.10D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(Float.NaN, 0.10D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F, -0.01D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F,
                Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F,
                0.10D, Float.NaN));
    }

    @Test
    void miniatureUsesTheSharedHighFrequencyFlicker() {
        assertNotEquals(HolographicProjection.modelLightAtTime(0L),
            HolographicProjection.modelLightAtTime(33_333_333L));
    }
}
