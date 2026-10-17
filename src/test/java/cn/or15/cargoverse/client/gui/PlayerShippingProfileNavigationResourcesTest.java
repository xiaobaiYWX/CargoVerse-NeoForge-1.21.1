package cn.or15.cargoverse.client.gui;

import org.junit.jupiter.api.Test;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    void handbookItemHasItsOwnModelTextureAndAllStandardDisplayContexts() throws IOException {
        Path assets = Path.of("src", "main", "resources", "assets", "cargoverse");
        var model = JsonParser.parseString(Files.readString(assets.resolve(
            "models/item/player_shipping_profile.json"))).getAsJsonObject();
        assertFalse(model.has("parent"), "The handbook must not fall back to the vanilla book sprite");
        assertFalse(model.getAsJsonArray("elements").isEmpty());
        assertEquals("cargoverse:item/player_shipping_profile", model.getAsJsonObject("textures").get("0").getAsString());
        assertEquals("cargoverse:item/player_shipping_profile", model.getAsJsonObject("textures").get("particle").getAsString());
        for (String context : new String[]{"thirdperson_righthand", "thirdperson_lefthand",
            "firstperson_righthand", "firstperson_lefthand", "ground", "gui", "head", "fixed"}) {
            assertTrue(model.getAsJsonObject("display").has(context), "Missing display context: " + context);
        }
        assertDimensions(assets.resolve("textures/item/player_shipping_profile.png"), 32, 32);
    }

    private static void assertDimensions(Path path, int width, int height)
        throws IOException {
        var image = ImageIO.read(path.toFile());
        assertNotNull(image, () -> "Missing or invalid image: " + path);
        assertEquals(width, image.getWidth(), path.toString());
        assertEquals(height, image.getHeight(), path.toString());
    }
}
