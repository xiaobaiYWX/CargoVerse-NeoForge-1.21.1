package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoTerminalScreenModularityArchitectureTest {
    private static final Path SCREENS = Path.of("src/main/java/cn/or15/cargoverse/client/screen");

    @Test
    void terminalScreensRemainThinOrchestrators() throws IOException {
        String identifier = Files.readString(SCREENS.resolve("ShipIdentifierScreen.java"));
        String spawner = Files.readString(SCREENS.resolve("CargoSpawnerScreen.java"));

        assertTrue(identifier.lines().count() <= 460, "ShipIdentifierScreen grew beyond its orchestration boundary");
        assertTrue(spawner.lines().count() <= 425, "CargoSpawnerScreen grew beyond its orchestration boundary");
        assertTrue(identifier.contains("this.usePanel.render("));
        assertTrue(spawner.contains("this.usePanel.render("));

        assertFalse(identifier.contains("ShipSensorRangePreview.show("),
            "Range-preview lifecycle belongs in ShipIdentifierRangePreviewController");
        assertFalse(spawner.contains("CARGO_STOCK_ICON"),
            "Stock-grid rendering belongs in CargoStockPanel");
        assertFalse(spawner.contains("CargoShippingLicense.hasRequiredLicense("),
            "Purchase eligibility belongs in CargoSpawnerPurchasePolicy");
        assertFalse(spawner.contains("instanceof CargoSpawnerBlockEntity"),
            "Live configuration access belongs in CargoSpawnerConfigAccess");
    }

    @Test
    void extractedScreenModulesRemainPresent() {
        List<String> modules = List.of(
            "CargoTerminalScreenSupport.java",
            "CargoVerticalScrollSlider.java",
            "ShipIdentifierScreenLayout.java",
            "ShipIdentifierScreenState.java",
            "ShipIdentifierUsePanel.java",
            "ShipIdentifierRangePreviewController.java",
            "ShipIdentifierInputController.java",
            "CargoSpawnerScreenLayout.java",
            "CargoSpawnerScreenState.java",
            "CargoSpawnerUsePanel.java",
            "CargoSpawnerConfigAccess.java",
            "CargoSpawnerPurchasePolicy.java",
            "CargoSpawnerInputController.java",
            "CargoStockPanel.java",
            "../gui/CargoGoodIcon.java"
        );
        for (String module : modules) {
            assertTrue(Files.isRegularFile(SCREENS.resolve(module)), "Missing screen module: " + module);
        }
    }
}
