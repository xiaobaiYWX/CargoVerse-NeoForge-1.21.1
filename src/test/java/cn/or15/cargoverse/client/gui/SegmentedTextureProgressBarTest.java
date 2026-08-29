package cn.or15.cargoverse.client.gui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SegmentedTextureProgressBarTest {
    @Test
    void fillsCompleteTilesAndClampsProgress() {
        var bar = new SegmentedTextureProgressBar(20, 6, 11, 1);
        assertEquals(0, bar.filledSegments(0));
        assertEquals(15, bar.filledSegments(0.73));
        assertEquals(20, bar.filledSegments(1));
        assertEquals(20, bar.filledSegments(8));
        assertEquals(0, bar.filledSegments(-1));
        assertEquals(0, bar.filledSegments(Double.NaN));
        assertEquals(20, bar.filledSegments(Double.POSITIVE_INFINITY));
        assertEquals(0, bar.filledSegments(Double.NEGATIVE_INFINITY));
    }

    @Test
    void geometryHasNoTrailingGap() {
        var bar = new SegmentedTextureProgressBar(20, 6, 11, 1);
        assertEquals(139, bar.width());
        assertEquals(11, bar.height());
        assertEquals(6, new SegmentedTextureProgressBar(1, 6, 11, 9).width());
        assertThrows(IllegalArgumentException.class, () -> new SegmentedTextureProgressBar(0, 6, 11, 1));
        assertThrows(IllegalArgumentException.class, () -> new SegmentedTextureProgressBar(20, 0, 11, 1));
        assertThrows(IllegalArgumentException.class, () -> new SegmentedTextureProgressBar(20, 6, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new SegmentedTextureProgressBar(20, 6, 11, -1));
    }

    @Test
    void suppliedTilesAreSeparateGreenAndGrayTextures() throws Exception {
        Path assets = Path.of("src/main/resources/assets/cargoverse/textures/gui/elements");
        var filled = ImageIO.read(assets.resolve("progress_filled.png").toFile());
        var empty = ImageIO.read(assets.resolve("progress_empty.png").toFile());
        assertNotNull(filled);
        assertNotNull(empty);
        assertEquals(57, filled.getWidth());
        assertEquals(96, filled.getHeight());
        assertEquals(filled.getWidth(), empty.getWidth());
        assertEquals(filled.getHeight(), empty.getHeight());
        int green = filled.getRGB(28, 48), gray = empty.getRGB(28, 48);
        assertTrue(((green >> 8) & 255) > ((green >> 16) & 255));
        assertEquals((gray >> 16) & 255, (gray >> 8) & 255);
        assertEquals((gray >> 8) & 255, gray & 255);
        assertEquals(255, (gray >>> 24));
    }
}
