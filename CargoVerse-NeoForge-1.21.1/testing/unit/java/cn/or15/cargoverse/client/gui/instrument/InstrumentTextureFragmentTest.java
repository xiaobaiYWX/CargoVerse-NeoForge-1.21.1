package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InstrumentTextureFragmentTest {
    @Test void partialScanMapsIntoItsOwnAtlasRegion() {
        var fragment=InstrumentTextureFragment.clip(new SurfaceRect(0,0,28,28),new SurfaceRect(7,0,14,14))
            .within(96,66,28,28,252,126);
        assertEquals(103,fragment.sourceLeft(252));
        assertEquals(117,fragment.sourceRight(252));
        assertEquals(66,fragment.sourceTop(126));
        assertEquals(80,fragment.sourceBottom(126));
        assertEquals(103F/252,fragment.u0(),0.000001F);
        assertEquals(80F/126,fragment.v1(),0.000001F);
    }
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
