package cn.or15.cargoverse.client.gui;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.*;

class CargoGoodIconResourcesTest {
    @Test
    void questionMarkIsPackagedAs32PixelTransparentPngSeparateFromWorldDecal() throws Exception {
        var path = CargoVerseTestKit.projectRoot().resolve("src/main/resources/assets/cargoverse")
            .resolve(CargoGoodIconResolver.NONE.getPath());
        var image = ImageIO.read(path.toFile());
        assertNotNull(image);
        assertEquals(32, image.getWidth());
        assertEquals(32, image.getHeight());
        assertTrue(image.getColorModel().hasAlpha());
        assertEquals(0, image.getRGB(0, 0) >>> 24);
        int solidPixels = 0, transparentPixels = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int alpha = image.getRGB(x, y) >>> 24;
                // Generated RGBA art may use near-opaque (253/254) pixels for its solid strokes.
                if (alpha >= 240) solidPixels++;
                if (alpha == 0) transparentPixels++;
            }
        }
        assertTrue(solidPixels > 80, "Fallback must have clearly visible strokes");
        assertTrue(transparentPixels > 300, "Fallback must not have an opaque background");
        assertNotEquals(cn.or15.cargoverse.trade.CargoClass.NONE.decalTexturePath(), CargoGoodIconResolver.NONE.getPath());
    }
}
