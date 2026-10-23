package cn.or15.cargoverse.client.screen;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CargoUnloadingConfirmationAssetTest {
    private static final Path ASSETS = Path.of(System.getProperty("cargoverse.projectDir"),
        "src/main/resources/assets/cargoverse");

    @Test void atlasRetainsItsNativePanelAndSeparateFullFillSprite() throws Exception {
        var image = ImageIO.read(ASSETS.resolve("textures/gui/cargo_unloading_confirmation.png").toFile());
        var layout = CargoTransferConfirmationLayout.UNLOADING;
        assertEquals(CargoTransferConfirmationLayout.WIDTH, image.getWidth());
        assertEquals(layout.atlasHeight(), image.getHeight());
        assertEquals(247, layout.panelHeight());
        assertEquals(255, image.getRGB(40, layout.actionY() + 6) >>> 24);
        assertEquals(255, image.getRGB(240, layout.actionY() + 9) >>> 24);
        assertEquals(0, image.getRGB(100, 248) >>> 24);
        int sourceY = CargoTransferConfirmationLayout.FILL_SOURCE_Y;
        assertTrue(sourceY >= layout.panelHeight());
        assertEquals(image.getHeight(), sourceY + CargoTransferConfirmationLayout.PROGRESS_HEIGHT);
        assertEquals(255, image.getRGB(1, sourceY) >>> 24);
        assertEquals(255, image.getRGB(180, sourceY) >>> 24);
        assertEquals(0, image.getRGB(182, sourceY + 2) >>> 24);
        // The fill is patterned and changes color along its width: never replace it with a flat fill.
        assertNotEquals(image.getRGB(10, sourceY + 2), image.getRGB(170, sourceY + 2));
    }

    @Test void progressAndControlsStayInsideTheirSeparateAtlasSections() {
        var layout = CargoTransferConfirmationLayout.UNLOADING;
        assertTrue(CargoTransferConfirmationLayout.PROGRESS_X + CargoTransferConfirmationLayout.PROGRESS_WIDTH <= 229);
        assertTrue(CargoTransferConfirmationLayout.LICENSE_BAR_Y > 138);
        assertTrue(CargoTransferConfirmationLayout.LICENSE_BAR_Y + CargoTransferConfirmationLayout.PROGRESS_HEIGHT
            < CargoTransferConfirmationLayout.REPUTATION_BAR_Y - 9);
        assertTrue(CargoTransferConfirmationLayout.REPUTATION_BAR_Y + CargoTransferConfirmationLayout.PROGRESS_HEIGHT < layout.actionY());
        assertTrue(layout.actionY() + 19 < layout.detailY());
        assertTrue(layout.detailY() + 17 + 9 <= layout.panelHeight());
        assertEquals(134, CargoTransferConfirmationLayout.LOADING.actionY());
        assertEquals(198, CargoTransferConfirmationLayout.LOADING.panelHeight());
    }

    @Test void fillWidthClampsAndKeepsTheNativeGradientScale() {
        assertEquals(0, CargoTransferConfirmationLayout.filledPixels(0, 100));
        assertEquals(91, CargoTransferConfirmationLayout.filledPixels(50, 100));
        assertEquals(182, CargoTransferConfirmationLayout.filledPixels(100, 100));
        assertEquals(182, CargoTransferConfirmationLayout.filledPixels(150, 100));
        assertEquals(0, CargoTransferConfirmationLayout.filledPixels(-10, 100));
        assertEquals(182, CargoTransferConfirmationLayout.filledPixels(500, 0));
        assertEquals(0, CargoTransferConfirmationLayout.filledPixels(Double.NaN, 100));
        assertEquals(0, CargoTransferConfirmationLayout.filledPixels(10, Double.POSITIVE_INFINITY));
    }

    @Test void bothLanguagesProvideUnloadingSpecificLabels() throws Exception {
        for (String language : new String[] {"zh_cn", "en_us"}) {
            var json = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + language + ".json"))).getAsJsonObject();
            for (String key : new String[] {"force_close_unload", "mass_unload_short", "license_progress", "reputation"}) {
                assertFalse(json.get("screen.cargoverse.cargo_transfer." + key).getAsString().isBlank());
            }
        }
    }
}
