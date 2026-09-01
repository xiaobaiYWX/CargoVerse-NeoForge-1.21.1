package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DeltaIndicatorResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/delta_indicator");

    @Test
    void assemblyTexturesKeepTheirAuthoredDimensions() throws Exception {
        assertDimensions("start_dial.png", 51, 44);
        assertDimensions("middle.png", 14, 44);
        assertDimensions("end.png", 14, 44);
        assertDimensions("pointer.png", 8, 20);
    }

    private static void assertDimensions(String name, int width, int height)
        throws Exception {
        var image = ImageIO.read(TEXTURES.resolve(name).toFile());
        assertNotNull(image, name);
        assertEquals(width, image.getWidth(), name);
        assertEquals(height, image.getHeight(), name);
    }
}
