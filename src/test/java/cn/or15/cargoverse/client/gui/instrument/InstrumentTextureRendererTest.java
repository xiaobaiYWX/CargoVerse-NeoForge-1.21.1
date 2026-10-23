package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.worldui.SurfaceRect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentTextureRendererTest {
    @Test
    void landscapeAndPortraitTexturesAreCenteredWithoutDeformation() {
        SurfaceRect viewport = new SurfaceRect(10, 20, 40, 30);

        assertEquals(new SurfaceRect(10, 25, 40, 20),
            InstrumentTextureRenderer.fitAspect(viewport, 2, 1));
        assertEquals(new SurfaceRect(22.5D, 20, 15, 30),
            InstrumentTextureRenderer.fitAspect(viewport, 1, 2));
    }

    @Test
    void textureDimensionsMustBePositive() {
        assertThrows(IllegalArgumentException.class,
            () -> InstrumentTextureRenderer.fitAspect(
                new SurfaceRect(0, 0, 10, 10), 16, -1));
    }

    @Test
    void aspectFitNeverProducesNegativePaddingOrExceedsTheViewportByRoundoff() {
        SurfaceRect horizontal = InstrumentTextureRenderer.fitAspect(new SurfaceRect(0, 0, 160, 32), 294, 41);
        assertEquals(0.0D, horizontal.x());
        assertEquals(160.0D, horizontal.width());
        assertTrue(horizontal.right() <= 160);

        SurfaceRect vertical = InstrumentTextureRenderer.fitAspect(new SurfaceRect(0, 0, 32, 160), 41, 294);
        assertEquals(0.0D, vertical.y());
        assertEquals(160.0D, vertical.height());
        assertTrue(vertical.bottom() <= 160);
    }
}
