package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CargoGoodIconComponentArchitectureTest {
    private static final Path CLIENT = CargoVerseTestKit.projectRoot()
        .resolve("src/main/java/cn/or15/cargoverse/client");

    @Test
    void everyExistingCargoIconSurfaceCallsTheReusableComponent() throws Exception {
        for (String path : List.of("screen/CargoHandlingTerminalScreen.java",
            "screen/CargoTransferScreenSupport.java", "screen/CargoSpawnerUsePanel.java",
            "screen/ShipIdentifierUsePanel.java", "screen/CargoGoodIconPanel.java", "trademap/TradeMapMarkerInfoPanel.java")) {
            String source = Files.readString(CLIENT.resolve(path));
            assertTrue(source.contains("CargoGoodIcon.render"), path);
            assertFalse(source.contains("setCargoGood("), path);
            assertFalse(source.contains("TradePointCargoIconRenderer"), path);
            assertFalse(source.contains("CargoGoodNames.icon("), path);
        }
        assertFalse(Files.exists(CLIENT.resolve("screen/CargoGoodIconRenderer.java")));
        assertFalse(Files.exists(CLIENT.resolve("screen/TradePointCargoIconRenderer.java")));
    }

    @Test
    void componentOwnsHoverAndNeverUsesCargoClassTextures() throws Exception {
        String component = Files.readString(CLIENT.resolve("gui/CargoGoodIcon.java"));
        String resolver = Files.readString(CLIENT.resolve("gui/CargoGoodIconResolver.java"));
        assertTrue(component.contains("containsPointInScissor"));
        assertTrue(component.contains("setTooltipForNextRenderPass(CargoGoodNames.name(cargoGood))"));
        assertTrue(component.contains("graphics.pose().last().pose()"));
        assertTrue(component.contains("private static void renderTexture"));
        for (String source : List.of(component, resolver)) {
            assertFalse(source.contains("CargoClass"));
            assertFalse(source.contains("textures/block/decal"));
        }
        assertFalse(Files.readString(CLIENT.resolve("CargoGoodNames.java")).contains("CargoClass"));
    }

    @Test
    void productionLineInstrumentDisplayUsesTheCargoGoodIconAdapter() throws Exception {
        String component = Files.readString(CLIENT.resolve("gui/CargoGoodIcon.java"));
        String display = Files.readString(CLIENT.resolve(
            "gui/terminal/ProductionLineTerminalMainDisplay.java"));
        assertTrue(component.contains("IconMonitor.Icon monitorIcon("));
        assertTrue(display.contains("CargoGoodIcon.monitorIcon("));
        assertFalse(display.contains("CargoGoodNames.icon("));
    }
}
