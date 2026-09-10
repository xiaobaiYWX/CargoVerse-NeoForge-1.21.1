package cn.or15.cargoverse.client.gui;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PlayerShippingProfileNavigationResourcesTest {
    private static final Path CHAPTER_TABS = Path.of("src", "main",
        "resources", "assets", "cargoverse", "textures", "gui",
        "player_shipping_profile", "navigation", "chapter_tabs");

    @Test
    void providesOneCompleteTextureSetForEveryChapter() throws IOException {
        for (int chapter = 1; chapter <= 5; chapter++) {
            Path tag = CHAPTER_TABS.resolve("tag" + chapter);
            assertDimensions(tag.resolve("start.png"), 25, 29);
            assertDimensions(tag.resolve("central.png"), 13, 29);
            assertDimensions(tag.resolve("end.png"), 12, 29);
        }
    }

    private static void assertDimensions(Path path, int width, int height)
        throws IOException {
        var image = ImageIO.read(path.toFile());
        assertNotNull(image, () -> "Missing or invalid image: " + path);
        assertEquals(width, image.getWidth(), path.toString());
        assertEquals(height, image.getHeight(), path.toString());
    }
}
