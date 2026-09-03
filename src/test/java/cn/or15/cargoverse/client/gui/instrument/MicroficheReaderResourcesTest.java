package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class MicroficheReaderResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/microfiche_reader");

    @Test
    void frameTexturesKeepTheirAuthoredDimensions() throws Exception {
        assertDimensions("corner.png", 14, 16);
        assertDimensions("side.png", 10, 10);
        assertDimensions("top_edge.png", 20, 6);
    }

    private static void assertDimensions(String name, int width, int height)
        throws Exception {
        var image = ImageIO.read(TEXTURES.resolve(name).toFile());
        assertNotNull(image, name);
        assertEquals(width, image.getWidth(), name);
        assertEquals(height, image.getHeight(), name);
    }
}
