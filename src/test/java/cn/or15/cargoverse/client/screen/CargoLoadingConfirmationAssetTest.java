package cn.or15.cargoverse.client.screen;

import javax.imageio.ImageIO;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CargoLoadingConfirmationAssetTest {
    @Test void atlasRetainsNativeSizeAndOpaqueControls() throws Exception {
        var file = Path.of(System.getProperty("cargoverse.projectDir"),
            "src/main/resources/assets/cargoverse/textures/gui/cargo_loading_confirmation.png");
        var image = ImageIO.read(file.toFile());
        assertEquals(256, image.getWidth());
        assertEquals(198, image.getHeight());
        assertEquals(255, image.getRGB(40, 140) >>> 24);
        assertEquals(255, image.getRGB(240, 143) >>> 24);
    }
}
