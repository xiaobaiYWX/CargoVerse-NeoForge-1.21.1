package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InstrumentTextureFragmentTest {
    @Test
    void clippingPreservesNormalizedTextureCoordinates() {
        InstrumentTextureFragment fragment = InstrumentTextureFragment.clip(
            new SurfaceRect(10, 20, 40, 20),
            new SurfaceRect(20, 25, 20, 10));

        assertEquals(new SurfaceRect(20, 25, 20, 10), fragment.bounds());
        assertEquals(0.25F, fragment.u0());
        assertEquals(0.25F, fragment.v0());
        assertEquals(0.75F, fragment.u1());
        assertEquals(0.75F, fragment.v1());
        assertEquals(16, fragment.sourceLeft(64));
        assertEquals(48, fragment.sourceRight(64));
    }

    @Test
    void nonOverlappingRectanglesProduceNoFragment() {
        assertNull(InstrumentTextureFragment.clip(
            new SurfaceRect(0, 0, 10, 10),
            new SurfaceRect(10, 0, 5, 5)));
    }

    @Test
    void clipsATextureTranslatedAboveTheSurfaceWithoutCreatingNegativeBounds() {
        InstrumentTextureFragment fragment =
            InstrumentTextureFragment.clipTranslated(
                new SurfaceRect(10, 20, 16, 16),
                new SurfaceRect(10, 20, 80, 40),
                0.0D, -8.0D);

        assertEquals(new SurfaceRect(10, 20, 16, 8), fragment.bounds());
        assertEquals(0.0F, fragment.u0());
        assertEquals(0.5F, fragment.v0());
        assertEquals(1.0F, fragment.u1());
        assertEquals(1.0F, fragment.v1());
    }

    @Test
    void translatedTextureOutsideTheViewportIsSkipped() {
        assertNull(InstrumentTextureFragment.clipTranslated(
            new SurfaceRect(10, 20, 16, 16),
            new SurfaceRect(10, 20, 80, 40),
            0.0D, -40.0D));
    }
}
