package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HolographicProjectionResourcesTest {
    @Test
    void projectorBaseKeepsItsAuthoredModelAndTextureDimensions()
        throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        Path model = root.resolve(
            "src/main/resources/assets/cargoverse/models/gui/instrument/holographic_projection.json");
        Path texture = root.resolve(
            "src/main/resources/assets/cargoverse/textures/gui/instruments/holographic_projection/holographic_projection.png");
        assertTrue(Files.isRegularFile(model));
        var image = ImageIO.read(texture.toFile());
        assertNotNull(image);
        assertEquals(16, image.getWidth());
        assertEquals(16, image.getHeight());
        String source = Files.readString(model);
        assertTrue(source.contains("[6.5, 0, 6.5]"));
        assertTrue(source.contains("[9.5, 1, 9.5]"));
        assertTrue(source.contains(
            "cargoverse:gui/instruments/holographic_projection/holographic_projection"));
    }
}
