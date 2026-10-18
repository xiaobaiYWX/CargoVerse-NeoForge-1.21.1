package cn.or15.cargoverse.block;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MassTrimDefinitionTest {
    private static final Path RESOURCES = CargoVerseTestKit.projectRoot().resolve("src/main/resources");

    @Test void nativeSableDefinitionMapsEverySignalToTheSameMassWithoutAnExtraBaseWeight() throws Exception {
        var definition = json("data/cargoverse/physics_block_properties/mass_trim_block.json");
        assertEquals("cargoverse:mass_trim_block", definition.get("selector").getAsString());
        assertEquals(0, definition.getAsJsonObject("properties").get("sable:mass").getAsDouble());
        var overrides = definition.getAsJsonObject("overrides");
        assertEquals(15, overrides.size());
        for (int power = 1; power <= 15; power++) {
            assertEquals(power, overrides.getAsJsonObject("power=" + power).get("sable:mass").getAsDouble());
        }
    }

    @Test void blockAndItemShareTheExportedModelAndLootReturnsTheBlock() throws Exception {
        assertEquals("cargoverse:block/mass_trim_block", json("assets/cargoverse/blockstates/mass_trim_block.json")
            .getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        var model = json("assets/cargoverse/models/block/mass_trim_block.json");
        assertEquals("minecraft:block/block", model.get("parent").getAsString());
        assertEquals(7, model.getAsJsonArray("elements").size());
        assertTrue(model.getAsJsonObject("display").has("gui"));
        assertEquals("cargoverse:block/mass_trim_block",
            json("assets/cargoverse/models/item/mass_trim_block.json").get("parent").getAsString());
        assertEquals("cargoverse:mass_trim_block",
            json("data/cargoverse/loot_table/blocks/mass_trim_block.json").getAsJsonArray("pools").get(0)
                .getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
    }

    @Test void onlyTheCoreFacesUseTintAndEveryTextureExists() throws Exception {
        var model = json("assets/cargoverse/models/block/mass_trim_block.json");
        int tintedFaces = 0;
        for (var entry : model.getAsJsonArray("elements")) {
            var element = entry.getAsJsonObject();
            boolean core = element.has("name") && element.get("name").getAsString().equals("core");
            for (var faceEntry : element.getAsJsonObject("faces").entrySet()) {
                var face = faceEntry.getValue().getAsJsonObject();
                assertEquals(core, face.has("tintindex"));
                if (core) {
                    assertEquals(0, face.get("tintindex").getAsInt());
                    assertEquals("#1", face.get("texture").getAsString());
                    tintedFaces++;
                } else {
                    assertEquals("#0", face.get("texture").getAsString());
                }
            }
        }
        assertEquals(6, tintedFaces);
        for (var texture : model.getAsJsonObject("textures").entrySet()) {
            String path = texture.getValue().getAsString().replace("cargoverse:", "assets/cargoverse/textures/");
            var image = javax.imageio.ImageIO.read(RESOURCES.resolve(path + ".png").toFile());
            assertNotNull(image, path);
            assertTrue(image.getWidth() > 0 && image.getHeight() > 0);
        }
    }

    private static JsonObject json(String path) throws Exception {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(path))).getAsJsonObject();
    }
}
