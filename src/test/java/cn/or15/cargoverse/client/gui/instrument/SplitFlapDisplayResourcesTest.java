package cn.or15.cargoverse.client.gui.instrument;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class SplitFlapDisplayResourcesTest {
    private static final Path TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/resources/assets/cargoverse/textures/gui/instruments/split_flap");

    @Test
    void allThreeAssemblyPiecesKeepTheSameAuthoredDimensions() throws Exception {
        for (String name : List.of("left_end.png", "middle.png", "right_end.png")) {
            var image = ImageIO.read(TEXTURES.resolve(name).toFile());
            assertNotNull(image, name);
            assertEquals(SplitFlapDisplay.TILE_WIDTH, image.getWidth(), name);
            assertEquals(SplitFlapDisplay.TILE_HEIGHT, image.getHeight(), name);
        }
    }
}
