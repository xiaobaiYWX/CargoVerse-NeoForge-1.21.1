package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class CompactPercentageBarResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/compact_percentage_bar");

    @Test
    void componentTexturesKeepTheirAuthoredDimensions() throws Exception {
        assertDimensions("background.png",
            CompactPercentageBar.NATIVE_WIDTH, CompactPercentageBar.NATIVE_HEIGHT);
        assertDimensions("progress_bar.png", 7, 16);
    }

    private static void assertDimensions(String name, int width, int height)
        throws Exception {
        var image = ImageIO.read(TEXTURES.resolve(name).toFile());
        assertNotNull(image, name);
        assertEquals(width, image.getWidth(), name);
        assertEquals(height, image.getHeight(), name);
    }
}
