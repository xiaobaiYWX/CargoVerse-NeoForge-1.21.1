package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CargoTransferTerminalArchitectureTest {
    @Test
    void loadingAndHandlingScreensShareTheTransferLayoutAndPreviewQuantity() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/client/screen");
        String loading = Files.readString(root.resolve("CargoLoadingTerminalScreen.java"));
        String handling = Files.readString(root.resolve("CargoHandlingTerminalScreen.java"));
        assertTrue(Files.isRegularFile(root.resolve("CargoTransferScreenSupport.java")));
        for (String screen : new String[]{loading, handling}) {
            assertTrue(screen.contains("CargoTransferScreenSupport.renderStockRow"));
            assertTrue(screen.contains("CargoTransferScreenSupport.renderGoodDetails"));
            assertTrue(screen.contains("quantityBox"));
            assertTrue(screen.contains("quantityBox.setHint(tr(\"label.trade_quantity\"))"));
            assertTrue(screen.contains("info.total_price"));
            assertTrue(screen.contains("TradePointCargoIconRenderer.render"));
            assertTrue(screen.contains("CargoTransferScreenSupport.PREVIEW_MODEL_Y"));
            assertTrue(screen.contains("CargoTransferScreenSupport.PREVIEW_W, CargoTransferScreenSupport.PREVIEW_SCISSOR_H"));
            assertTrue(screen.contains("CargoTransferScreenSupport.TRANSACTION_STATUS_Y"));
            assertTrue(screen.contains("CargoTransferScreenSupport.TRANSACTION_CONTROL_Y"));
            assertTrue(screen.contains("getString(), 1.2F,"));
            assertTrue(screen.contains("CargoTransferScreenSupport.renderScrollBar"));
            assertTrue(screen.contains("int localMouseX = mouseX - leftPos"));
            assertTrue(screen.contains("int iconX = x + 71"));
            assertFalse(screen.contains("graphics.drawString(font, tr(\"label.trade_quantity\")"));
            assertFalse(screen.contains("graphics.drawString(font, tr(\"label.scanned_containers\")"));
            assertTrue(screen.contains("feedback.isBlank() && requested > 0"));
        }
        String support = Files.readString(root.resolve("CargoTransferScreenSupport.java"));
        assertTrue(support.contains("STOCK_ROWS_VISIBLE = 5"));
        assertTrue(support.contains("CONTAINER_ROWS_VISIBLE = 7"));
        assertTrue(support.contains("PREVIEW_H = 104"));
        assertTrue(support.contains("PREVIEW_SCISSOR_H = PREVIEW_H + 5"));
        assertTrue(support.contains("PREVIEW_MODEL_Y = PREVIEW_Y - 4"));
        assertTrue(support.contains("TRANSACTION_STATUS_Y = 193"));
        assertTrue(support.contains("TRANSACTION_CONTROL_Y = TOP_Y + RIGHT_H - 18"));
        assertTrue(support.contains("MUTED_STOCK_PROGRESS"));
        assertTrue(support.contains("widget/scroller_background"));
        assertTrue(support.contains("widget/scroller"));
        assertTrue(support.contains("SCROLLBAR_W = 4, SCROLLBAR_THUMB_H = 32"));
        assertTrue(support.contains("graphics.blitSprite(SCROLLER_BACKGROUND"));
        assertTrue(support.contains("graphics.blitSprite(SCROLLER"));
        assertFalse(support.contains("if (totalRows <= visibleRows || height <= 0) return"));
        assertTrue(support.contains("graphics.fill(x - 2, y - 3"));
        assertTrue(support.contains("LEFT_X + LEFT_W - 3"));
        assertFalse(support.contains("graphics.drawString(font, cargoName(good.cargoGood())"));
        assertTrue(loading.contains("CargoTransactionQuantity.loading"));
        assertTrue(handling.contains("CargoTransactionQuantity.unloading"));
    }

    @Test
    void transferScreensUseTheTradePointCanvasWithoutRuntimeGuiScaling() throws Exception {
        Path screenRoot = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/client/screen");
        String transferLayout = Files.readString(screenRoot.resolve("CargoTransferScreenSupport.java"));
        String tradePointLayout = Files.readString(screenRoot.resolve("TradePointScreenLayout.java"));
        assertTrue(transferLayout.contains("WIDTH = 413, HEIGHT = 233"));
        assertTrue(tradePointLayout.contains("WIDTH = 413"));
        assertTrue(tradePointLayout.contains("HEIGHT = 233"));
        assertFalse(Files.exists(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/client/gui/GuiScaleNormalizer.java")));
        assertFalse(Files.readString(screenRoot.resolve("CargoLoadingTerminalScreen.java"))
            .contains("getGuiScale"));
        assertFalse(Files.readString(screenRoot.resolve("CargoHandlingTerminalScreen.java"))
            .contains("getGuiScale"));
    }

    @Test
    void transactionPacketsCarryTheRequestedUnitCount() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse/network");
        String loading = Files.readString(root.resolve("TriggerCargoLoadingPacket.java"));
        String handling = Files.readString(root.resolve("TriggerCargoHandlingUnloadPacket.java"));
        assertTrue(loading.contains("String cargoGood, int units"));
        assertTrue(handling.contains("long shipId, int units"));
        assertTrue(loading.contains("buf.writeVarInt(Math.max(0, packet.units()))"));
        assertTrue(handling.contains("buf.writeVarInt(Math.max(0, packet.units()))"));
    }

    @Test
    void playerFacingCargoQuantitiesUseLowercaseT() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String support = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/CargoTransferScreenSupport.java"));
        String inputPanel = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/TradePointInputInventoryPanel.java"));
        String outputPanel = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/TradePointOutputResourcesPanel.java"));
        String chinese = Files.readString(root.resolve("src/main/resources/assets/cargoverse/lang/zh_cn.json"));
        String english = Files.readString(root.resolve("src/main/resources/assets/cargoverse/lang/en_us.json"));
        assertTrue(support.contains("CargoUnitFormatter.range(current, maximum)"));
        assertTrue(inputPanel.contains("CargoUnitFormatter.range(entry.supply(), entry.maxSupply())"));
        assertTrue(outputPanel.contains("CargoUnitFormatter.range(entry.supply(), entry.maxSupply())"));
        assertTrue(chinese.contains("\"交易数量（t）\""));
        assertTrue(chinese.contains("\"容量：%s/%st\""));
        assertTrue(english.contains("\"Trade amount (t)\""));
        assertTrue(english.contains("\"Capacity: %s/%st\""));
        assertFalse(chinese.contains(" 单位"));
    }
}
