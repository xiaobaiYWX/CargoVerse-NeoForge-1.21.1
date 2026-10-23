package cn.or15.cargoverse.client.screen;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CargoTransferConfirmationLayoutTest {
    @Test void metricTextCentersOnTheActualSlotsInBothAtlases() throws Exception {
        var assets = Path.of(System.getProperty("cargoverse.projectDir"),
            "src/main/resources/assets/cargoverse/textures/gui");
        for (String atlas : new String[] {"cargo_loading_confirmation.png", "cargo_unloading_confirmation.png"}) {
            var image = ImageIO.read(assets.resolve(atlas).toFile());
            for (int row : new int[] {23, 59, 95}) {
                var value = CargoTransferConfirmationLayout.metricValueBox(row);
                var delta = CargoTransferConfirmationLayout.metricDeltaBox(row);
                assertEquals(143.5F, value.textX(0));
                assertEquals(217.0F, delta.textX(0));
                for (var box : new CargoTransferConfirmationLayout.TextBox[] {value, delta}) {
                    // Native gray slot's last row is followed by its white bottom bevel.
                    assertEquals(0xFF8B8B8B, image.getRGB(box.x() + box.width() / 2, box.y() + box.height() - 1));
                    assertEquals(0xFFFFFFFF, image.getRGB(box.x() + box.width() / 2, box.y() + box.height()));
                    float textWidth = 40.8F, textHeight = 9 * 0.85F;
                    assertEquals(box.x() + box.width() / 2.0F, box.textX(textWidth) + textWidth / 2, 0.0001F);
                    assertEquals(box.y() + box.height() / 2.0F, box.textY(textHeight) + textHeight / 2, 0.0001F);
                }
            }
        }
    }

    @Test void detailsUseTheSameAlignmentAndOffsetsForLoadingAndUnloading() {
        for (var layout : new CargoTransferConfirmationLayout[] {
            CargoTransferConfirmationLayout.LOADING, CargoTransferConfirmationLayout.UNLOADING}) {
            assertEquals(layout.detailY() + 3, layout.detailLabelY());
            assertEquals(layout.detailY() + 16, layout.detailValueY());
            assertTrue(layout.detailValueY() + 9 * 0.85F + 0.85F < layout.panelHeight());
        }
        assertEquals(8, CargoTransferConfirmationLayout.detailLeft(0));
        assertEquals(90, CargoTransferConfirmationLayout.detailLeft(1));
        assertEquals(172, CargoTransferConfirmationLayout.detailLeft(2));
        assertEquals(46, CargoTransferConfirmationLayout.detailCenter(0));
        assertEquals(128, CargoTransferConfirmationLayout.detailCenter(1));
        assertEquals(210, CargoTransferConfirmationLayout.detailCenter(2));
        assertEquals(6, CargoTransferConfirmationLayout.CONFIRM_TEXT_Y);
    }

    @Test void loweredProgressTextRemainsAboveTheUnmovedFillSprites() {
        for (int barY : new int[] {CargoTransferConfirmationLayout.LICENSE_BAR_Y,
            CargoTransferConfirmationLayout.REPUTATION_BAR_Y}) {
            assertEquals(barY - 7, CargoTransferConfirmationLayout.progressTextY(barY));
            assertTrue(CargoTransferConfirmationLayout.progressTextY(barY) + 9 * 0.65F < barY);
        }
        assertEquals(151, CargoTransferConfirmationLayout.LICENSE_BAR_Y);
        assertEquals(170, CargoTransferConfirmationLayout.REPUTATION_BAR_Y);
    }
}
