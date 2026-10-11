package cn.or15.cargoverse.architecture;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class WorldUiButtonComponentResourcesTest {
    private static final Path ROOT = Path.of(
        "src/main/resources/assets/cargoverse");

    @Test
    void normalButtonKeepsAuthoredModelAndTextureDimensions() throws Exception {
        Path modelPath = ROOT.resolve(
            "models/block/world_ui/button/normal.json");
        var model = JsonParser.parseString(Files.readString(modelPath))
            .getAsJsonObject();
        assertEquals("cargoverse:block/world_ui/button/normal",
            model.getAsJsonObject("textures").get("0").getAsString());
        var element = model.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(6.5D, element.getAsJsonArray("from").get(0).getAsDouble());
        assertEquals(0.0D, element.getAsJsonArray("from").get(1).getAsDouble());
        assertEquals(7.0D, element.getAsJsonArray("from").get(2).getAsDouble());
        assertEquals(9.5D, element.getAsJsonArray("to").get(0).getAsDouble());
        assertEquals(1.0D, element.getAsJsonArray("to").get(1).getAsDouble());
        assertEquals(9.0D, element.getAsJsonArray("to").get(2).getAsDouble());

        var texture = ImageIO.read(ROOT.resolve(
            "textures/block/world_ui/button/normal.png").toFile());
        assertNotNull(texture);
        assertEquals(16, texture.getWidth());
        assertEquals(16, texture.getHeight());
    }

    @Test
    void toggleSwitchKeepsSplitModelsPivotAndTexture() throws Exception {
        Path modelRoot = ROOT.resolve(
            "models/block/world_ui/button/toggle_switch");
        var base = JsonParser.parseString(Files.readString(
            modelRoot.resolve("base.json"))).getAsJsonObject();
        var handle = JsonParser.parseString(Files.readString(
            modelRoot.resolve("handle.json"))).getAsJsonObject();
        assertEquals(2, base.getAsJsonArray("elements").size());
        var lever = handle.getAsJsonArray("elements").get(0).getAsJsonObject();
        var rotation = lever.getAsJsonObject("rotation");
        assertEquals("x", rotation.get("axis").getAsString());
        assertEquals(-22.5D, rotation.get("angle").getAsDouble());
        assertEquals(8.0D, rotation.getAsJsonArray("origin").get(0).getAsDouble());
        assertEquals(1.0D, rotation.getAsJsonArray("origin").get(1).getAsDouble());
        assertEquals(9.0D, rotation.getAsJsonArray("origin").get(2).getAsDouble());
        var texture = ImageIO.read(ROOT.resolve(
            "textures/block/world_ui/button/toggle_switch.png").toFile());
        assertNotNull(texture);
        assertEquals(16, texture.getWidth());
        assertEquals(16, texture.getHeight());
    }

    @Test
    void largeButtonKeepsFourAuthoredColorVariants() throws Exception {
        Path modelRoot = ROOT.resolve(
            "models/block/world_ui/button/large_button");
        var template = JsonParser.parseString(Files.readString(
            modelRoot.resolve("template.json"))).getAsJsonObject();
        var element = template.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(6.0D, element.getAsJsonArray("from").get(0).getAsDouble());
        assertEquals(7.0D, element.getAsJsonArray("from").get(2).getAsDouble());
        assertEquals(10.0D, element.getAsJsonArray("to").get(0).getAsDouble());
        assertEquals(1.0D, element.getAsJsonArray("to").get(1).getAsDouble());
        assertEquals(10.0D, element.getAsJsonArray("to").get(2).getAsDouble());
        for (String color : java.util.List.of("grey", "green", "yellow", "red")) {
            var model = JsonParser.parseString(Files.readString(
                modelRoot.resolve(color + ".json"))).getAsJsonObject();
            assertEquals("cargoverse:block/world_ui/button/large_button/template",
                model.get("parent").getAsString());
            assertEquals("cargoverse:block/world_ui/button/large_button_" + color,
                model.getAsJsonObject("textures").get("button").getAsString());
            var texture = ImageIO.read(ROOT.resolve(
                "textures/block/world_ui/button/large_button_" + color + ".png")
                .toFile());
            assertNotNull(texture);
            assertEquals(16, texture.getWidth());
            assertEquals(16, texture.getHeight());
        }
    }

}
