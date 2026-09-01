package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointTerminalDecorativeArchitectureTest {
    private static final Path JAVA = Path.of("src/main/java/cn/or15/cargoverse");
    private static final Path ASSETS = Path.of("src/main/resources/assets/cargoverse");

    @Test
    void terminalRetainsItsDecorativeBlockAndResources() throws Exception {
        String block = Files.readString(JAVA.resolve("block/TradePointTerminalBlock.java"));
        String blocks = Files.readString(JAVA.resolve("registry/ModBlocks.java"));
        String items = Files.readString(JAVA.resolve("registry/ModItems.java"));
        String tabs = Files.readString(JAVA.resolve("registry/ModCreativeTabs.java"));

        assertTrue(block.contains("extends Block"));
        assertTrue(block.contains("FACING"));
        assertTrue(block.contains("EXTENSION"));
        assertTrue(block.contains("setPlacedBy("));
        assertFalse(block.contains("useWithoutItem("));
        assertFalse(block.contains("newBlockEntity("));
        assertFalse(block.contains("TradePointRegistrationService"));
        assertTrue(blocks.contains("BLOCKS.register(\"trade_point_terminal\""));
        assertTrue(items.contains("registerBlockItem(\"trade_point_terminal\""));
        assertTrue(tabs.contains("ModItems.TRADE_POINT_TERMINAL.get()"));

        for (String resource : List.of(
            "blockstates/trade_point_terminal.json",
            "models/block/trade_point_terminal.json",
            "models/item/trade_point_terminal.json",
            "textures/block/trade_point_terminal.png"
        )) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(resource)), resource);
        }
    }

    @Test
    void terminalInteractionStackIsAbsent() throws Exception {
        for (String source : List.of(
            "blockentity/TradePointTerminalBlockEntity.java",
            "menu/TradePointTerminalMenu.java",
            "client/screen/TradePointTerminalScreen.java",
            "client/screen/TradePointAdminConfigController.java",
            "client/screen/TradePointStateSyncController.java",
            "network/RequestTradePointStateSyncPacket.java",
            "network/TradePointStateSyncPacket.java",
            "network/UpdateTradePointTerminalConfigPacket.java"
        )) {
            assertFalse(Files.exists(JAVA.resolve(source)), source);
        }

        String blockEntities = Files.readString(JAVA.resolve("registry/ModBlockEntities.java"));
        String menus = Files.readString(JAVA.resolve("registry/ModMenus.java"));
        String client = Files.readString(JAVA.resolve("client/CargoVerseClient.java"));
        String network = Files.readString(JAVA.resolve("network/CargoVerseNetwork.java"));
        assertFalse(blockEntities.contains("TradePointTerminal"));
        assertFalse(menus.contains("TRADE_POINT_TERMINAL"));
        assertFalse(client.contains("TradePointTerminalScreen"));
        assertFalse(network.contains("TradePointStateSyncPacket"));
        assertFalse(network.contains("UpdateTradePointTerminalConfigPacket"));
    }
}
