package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargeTerminalScreenModularityArchitectureTest {
    private static final Path SCREENS = Path.of("src/main/java/cn/or15/cargoverse/client/screen");

    @Test
    void largeTerminalScreensRemainThinOrchestrators() throws IOException {
        String shipping = Files.readString(SCREENS.resolve("ShippingTerminalScreen.java"));

        assertTrue(shipping.lines().count() <= 180, "ShippingTerminalScreen grew beyond its orchestration boundary");
        assertTrue(shipping.contains("statsPanel.render("));
        assertTrue(shipping.contains("previewPanel.render("));

        assertFalse(shipping.contains("PacketDistributor"), "Shipping network actions belong in its detail controller");
        assertFalse(shipping.contains("drawRadar"), "Radar geometry belongs in ShippingStatsRadarPanel");
    }

    @Test
    void extractedTerminalModulesRemainPresent() {
        List<String> modules = List.of(
            "ShippingTerminalLayout.java",
            "ShippingCargoListPanel.java",
            "ShippingStatsRadarPanel.java",
            "ShippingLicensePanel.java",
            "ShippingCargoPreviewPanel.java",
            "ShippingCargoDetailController.java"
        );
        for (String module : modules) {
            assertTrue(Files.isRegularFile(SCREENS.resolve(module)), "Missing terminal screen module: " + module);
        }
    }
}
