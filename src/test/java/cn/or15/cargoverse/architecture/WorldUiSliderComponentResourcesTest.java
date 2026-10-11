package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiSliderComponentResourcesTest {
    private static final Path ROOT = Path.of("src/main/resources/assets/cargoverse");

    @Test
    void sliderModelsAndOriginalTextureArePackaged() throws Exception {
        Path track = ROOT.resolve("models/block/world_ui/slider/track.json");
        Path slider = ROOT.resolve("models/block/world_ui/slider/slider.json");
        Path texture = ROOT.resolve("textures/block/world_ui/slider/slider.png");

        assertTrue(Files.isRegularFile(track));
        assertTrue(Files.isRegularFile(slider));
        assertTrue(Files.isRegularFile(texture));
        assertTrue(Files.readString(track).contains("[16, 0.5, 1.5]"));
        assertTrue(Files.readString(slider).contains("[14, 0, 0.5]"));
        var image = ImageIO.read(texture.toFile());
        assertEquals(16, image.getWidth());
        assertEquals(16, image.getHeight());
    }

}
