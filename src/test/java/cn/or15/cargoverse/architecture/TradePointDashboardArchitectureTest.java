package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TradePointDashboardArchitectureTest {
    @Test
    void dashboardUsesExistingEconomySnapshotWithoutInventoryOrGuiScaleLogic() throws Exception {
        Path root = Path.of("src/main/java/cn/or15/cargoverse/client/screen");
        String screen = Files.readString(root.resolve("TradePointTerminalScreen.java"));
        String panel = Files.readString(root.resolve("TradePointDashboardPanel.java"));
        assertTrue(screen.contains("this.dashboardPanel.render("));
        assertTrue(screen.contains("this.stateSync.remainingTicks()"));
        assertTrue(panel.contains("snapshot.activity()"));
        assertTrue(panel.contains("snapshot.currentDayTradeValue()"));
        assertTrue(panel.contains("SegmentedTextureProgressBar"));
        assertTrue(panel.contains("setTooltipForNextRenderPass"));
        for (String source : List.of(screen, panel)) {
            assertFalse(source.contains("supplyEntries()"));
            assertFalse(source.contains("outputCargoUnitsEntries()"));
            assertFalse(source.contains("CargoGoodIcon"));
            assertFalse(source.contains("getGuiScale"));
            assertFalse(source.contains("PacketDistributor"));
        }
        for (String removed : List.of("TradePointInputInventoryPanel.java", "TradePointOutputResourcesPanel.java", "TradePointInfoPanel.java")) {
            assertFalse(Files.exists(root.resolve(removed)), removed);
        }
    }

    @Test
    void metricArtworkMatchesSourceDimensions() throws Exception {
        Path assets = Path.of("src/main/resources/assets/cargoverse/textures/gui/elements");
        String[] names = {"clock", "activity", "trade_value"};
        int[] widths = {134, 154, 139}, heights = {151, 94, 133};
        for (int i = 0; i < names.length; i++) {
            var image = ImageIO.read(assets.resolve(names[i] + ".png").toFile());
            assertNotNull(image);
            assertEquals(widths[i], image.getWidth());
            assertEquals(heights[i], image.getHeight());
        }
    }
}
