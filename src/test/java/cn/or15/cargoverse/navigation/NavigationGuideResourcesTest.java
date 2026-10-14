package cn.or15.cargoverse.navigation;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationGuideResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/cargoverse");

    @Test void stationaryBodyAndArrowAreSeparated() throws Exception {
        var body = json("models/block/navigation_guide/body.json");
        var arrow = json("models/block/navigation_guide/arrow.json");
        assertEquals(8, body.getAsJsonArray("elements").size());
        assertEquals(6, arrow.getAsJsonArray("elements").size());
        assertEquals("cargoverse:block/navigation_guide", arrow.getAsJsonObject("textures").get("0").getAsString());
        // Keep the author's static base and open underside; no rotating bearing replacement.
        assertEquals(0, body.getAsJsonArray("elements").get(1).getAsJsonObject()
            .getAsJsonArray("from").get(1).getAsInt());
        assertEquals(1, body.getAsJsonArray("elements").get(5).getAsJsonObject()
            .getAsJsonArray("from").get(1).getAsInt());
        assertEquals(6, body.getAsJsonArray("elements").get(5).getAsJsonObject()
            .getAsJsonArray("to").get(1).getAsInt());
        var variants = json("blockstates/navigation_guide.json").getAsJsonObject("variants");
        assertEquals(4, variants.size());
        var image = ImageIO.read(ASSETS.resolve("textures/block/navigation_guide.png").toFile());
        assertNotNull(image);
        assertEquals(32, image.getWidth());
        assertEquals(32, image.getHeight());
    }

    @Test void inventoryModelIncludesCreateGearAndShaftNotBearing() throws Exception {
        var item = json("models/item/navigation_guide.json");
        var textures = item.getAsJsonObject("textures");
        assertEquals("create:block/cogwheel", textures.get("gear_1_2").getAsString());
        assertEquals("create:block/axis", textures.get("shaft_0").getAsString());
        assertEquals("create:block/axis_top", textures.get("shaft_1").getAsString());
        assertTrue(textures.entrySet().stream().noneMatch(entry -> entry.getValue().getAsString().contains("bearing")));
        assertEquals(21, item.getAsJsonArray("elements").size());
        var shaft = item.getAsJsonArray("elements").get(20).getAsJsonObject();
        assertEquals("Axis", shaft.get("name").getAsString());
        assertEquals(0, shaft.getAsJsonArray("from").get(1).getAsInt());
        assertEquals(10, shaft.getAsJsonArray("to").get(1).getAsInt());
    }

    @Test void allModelTexturesUseResolvableNamespacedPaths() throws Exception {
        for (String path : new String[]{"models/block/navigation_guide/body.json",
            "models/block/navigation_guide/arrow.json", "models/item/navigation_guide.json"}) {
            var model = json(path);
            var textures = model.getAsJsonObject("textures");
            assertEquals("cargoverse:block/navigation_guide", textures.get("0").getAsString(), path);
            assertEquals("cargoverse:block/navigation_guide", textures.get("particle").getAsString(), path);
            for (var entry : textures.entrySet()) {
                String texture = entry.getValue().getAsString();
                assertTrue(texture.startsWith("cargoverse:") || texture.startsWith("create:"), texture);
                if (texture.startsWith("cargoverse:")) {
                    assertTrue(Files.isRegularFile(ASSETS.resolve("textures/"
                        + texture.substring("cargoverse:".length()) + ".png")), texture);
                }
            }
            for (var element : model.getAsJsonArray("elements")) {
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    String reference = face.getValue().getAsJsonObject().get("texture").getAsString();
                    assertTrue(reference.startsWith("#") && textures.has(reference.substring(1)), path + ": " + reference);
                }
            }
        }
    }

    private static com.google.gson.JsonObject json(String path) throws Exception {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject();
    }
}
