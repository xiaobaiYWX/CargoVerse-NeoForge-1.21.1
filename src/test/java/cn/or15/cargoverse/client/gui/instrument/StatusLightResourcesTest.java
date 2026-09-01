package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class StatusLightResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/status_light");

    @Test
    void allStatesKeepTheAuthoredLightDimensions() throws Exception {
        for (String name : new String[]{"off", "green", "yellow", "red"}) {
            var image = ImageIO.read(TEXTURES.resolve(name + ".png").toFile());
            assertNotNull(image, name);
            assertEquals(StatusLight.LIGHT_WIDTH, image.getWidth(), name);
            assertEquals(StatusLight.LIGHT_HEIGHT, image.getHeight(), name);
        }
    }
}
