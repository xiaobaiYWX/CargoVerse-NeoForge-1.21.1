package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.nio.file.*;
import com.google.gson.JsonParser;
import static org.junit.jupiter.api.Assertions.*;

class CargoInspectionAssetsTest {
    private static final Path ASSETS=Path.of(System.getProperty("cargoverse.projectDir"),"src/main/resources/assets/cargoverse");
    @Test void allAtlasSectionsRemainWithinTheNativeTexture() throws Exception {
        var image=ImageIO.read(ASSETS.resolve("textures/gui/cargo_inspection.png").toFile());
        assertEquals(256,image.getWidth());assertEquals(256,image.getHeight());
        assertEquals(255,image.getRGB(170,245)>>>24);
        assertEquals(0,image.getRGB(190,245)>>>24);
        for(int[] r:new int[][]{{0,0,200,108},{0,108,66,67},{0,189,117,20},{0,210,117,17},{0,228,117,6},{0,235,117,21},{160,238,22,18}}) {
            assertTrue(r[0]+r[2]<=image.getWidth());assertTrue(r[1]+r[3]<=image.getHeight());
        }
    }
    @Test void portableModelAndBothLanguagesExist() throws Exception {
        var model=JsonParser.parseString(Files.readString(ASSETS.resolve("models/item/cargo_information_pda.json"))).getAsJsonObject();
        assertEquals("minecraft:item/generated",model.get("parent").getAsString());
        assertEquals("minecraft:item/book",model.getAsJsonObject("textures").get("layer0").getAsString());
        assertFalse(model.has("elements"));
        for(var language: new String[]{"zh_cn","en_us"}) {
            var json=JsonParser.parseString(Files.readString(ASSETS.resolve("lang/"+language+".json"))).getAsJsonObject();
            assertFalse(json.get("item.cargoverse.cargo_information_pda").getAsString().isBlank());
            for(var key: new String[]{"title","owner","owner_label","price","mass","loss","loss_hint","empty","no_readings","scroll","clear_hint","owner_only"})
                assertTrue(json.has("screen.cargoverse.cargo_pda."+key));
        }
    }
}
