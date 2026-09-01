package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PercentageMeterResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/percentage_meter");

    @Test
    void componentTexturesKeepTheirAuthoredDimensions() throws Exception {
        assertDimensions("percentage_meter.png",
            PercentageMeter.NATIVE_WIDTH, PercentageMeter.NATIVE_HEIGHT);
        assertDimensions("progress_bar.png", 16, 7);
        assertDimensions("digital_display.png", 44, 17);
    }

    private static void assertDimensions(String name, int width, int height)
        throws Exception {
        var image = ImageIO.read(TEXTURES.resolve(name).toFile());
        assertNotNull(image, name);
        assertEquals(width, image.getWidth(), name);
        assertEquals(height, image.getHeight(), name);
    }
}
