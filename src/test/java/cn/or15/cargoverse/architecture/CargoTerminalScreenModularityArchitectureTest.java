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
        String tradePoint = Files.readString(SCREENS.resolve("TradePointTerminalScreen.java"));

        assertTrue(identifier.lines().count() <= 460, "ShipIdentifierScreen grew beyond its orchestration boundary");
        assertTrue(spawner.lines().count() <= 425, "CargoSpawnerScreen grew beyond its orchestration boundary");
        assertTrue(tradePoint.lines().count() <= 150,
            "TradePointTerminalScreen grew beyond its orchestration boundary");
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
        assertTrue(tradePoint.contains("this.prosperityPanel.render("));
        assertTrue(tradePoint.contains("this.inputInventoryPanel.render("));
        assertTrue(tradePoint.contains("this.outputResourcesPanel.render("));
        assertTrue(tradePoint.contains("this.infoPanel.render("));
        assertFalse(tradePoint.contains("PacketDistributor"),
            "Trade-point network actions belong in dedicated controllers");
        assertFalse(tradePoint.contains("SegmentedTextureProgressBar"),
            "Input inventory rendering belongs in TradePointInputInventoryPanel");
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
            "TradePointScreenLayout.java",
            "TradePointCargoIconRenderer.java",
            "TradePointProsperityPanel.java",
            "TradePointInputInventoryPanel.java",
            "TradePointOutputResourcesPanel.java",
            "TradePointInfoPanel.java",
            "TradePointAdminConfigController.java",
            "TradePointStateSyncController.java"
        );
        for (String module : modules) {
            assertTrue(Files.isRegularFile(SCREENS.resolve(module)), "Missing screen module: " + module);
        }
    }
}
