package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoTransferTerminalArchitectureTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot();

    @Test
    void legacyCargoHandlingTerminalIsCompletelyRemoved() throws Exception {
        Path java = ROOT.resolve("src/main/java/cn/or15/cargoverse");
        Path assets = ROOT.resolve("src/main/resources/assets/cargoverse");
        for (String path : List.of(
            "block/CargoHandlingTerminalBlock.java",
            "blockentity/CargoHandlingTerminalBlockEntity.java",
            "menu/CargoHandlingTerminalMenu.java",
            "client/screen/CargoHandlingTerminalScreen.java",
            "client/screen/CargoTransferScreenSupport.java",
            "network/TriggerCargoHandlingUnloadPacket.java",
            "trade/CargoHandlingService.java")) {
            assertFalse(Files.exists(java.resolve(path)), path);
        }
        for (String path : List.of(
            "blockstates/cargo_handling_terminal.json",
            "models/block/cargo_handling_terminal.json",
            "models/item/cargo_handling_terminal.json")) {
            assertFalse(Files.exists(assets.resolve(path)), path);
        }
        for (String path : List.of(
            "registry/ModBlocks.java", "registry/ModBlockEntities.java",
            "registry/ModItems.java", "registry/ModMenus.java",
            "registry/ModCreativeTabs.java", "client/CargoVerseClient.java",
            "network/CargoVerseNetwork.java")) {
            String source = Files.readString(java.resolve(path));
            assertFalse(source.contains("CargoHandlingTerminal"), path);
            assertFalse(source.contains("cargo_handling_terminal"), path);
            assertFalse(source.contains("CARGO_HANDLING_TERMINAL"), path);
        }
        for (String language : List.of("zh_cn.json", "en_us.json")) {
            String source = Files.readString(assets.resolve("lang/" + language));
            assertFalse(source.contains("cargo_handling_terminal"), language);
        }
    }

    @Test
    void physicalUnloaderOwnsTheRemainingTransactionAndAdminContracts()
        throws Exception {
        Path java = ROOT.resolve("src/main/java/cn/or15/cargoverse");
        String service = Files.readString(java.resolve(
            "trade/CargoUnloaderTransactionService.java"));
        String blockEntity = Files.readString(java.resolve(
            "blockentity/CargoUnloaderBlockEntity.java"));
        String admin = Files.readString(java.resolve(
            "client/screen/ContainerLoaderAdminScreen.java"));
        assertTrue(service.contains("public static Result tryUnload("));
        assertTrue(service.contains(
            "message.cargoverse.cargo_unloader.reason."));
        assertTrue(service.contains(
            "message.cargoverse.cargo_unloader.unloaded"));
        assertTrue(service.contains(
            "CargoPhysicalRefreshService.scheduleAfterTransaction"));
        assertFalse(service.contains("CargoHandlingTerminal"));
        assertTrue(blockEntity.contains("CargoTransferOrderService"));
        assertTrue(admin.contains(
            "screen.cargoverse.cargo_unloader_admin."));
    }

    @Test
    void transferSessionCoordinatorDelegatesPreviewCalculations()
        throws Exception {
        Path trade = ROOT.resolve("src/main/java/cn/or15/cargoverse/trade");
        String coordinator = Files.readString(trade.resolve(
            "CargoTransferOrderService.java"));
        String previewService = Files.readString(trade.resolve(
            "CargoTransferPreviewService.java"));

        assertTrue(coordinator.contains("CargoTransferPreviewService.create"));
        assertTrue(coordinator.contains(
            "CargoTransferPreviewService.resultPacket"));
        assertFalse(coordinator.contains("loadingPreview("));
        assertFalse(coordinator.contains("unloadingPreview("));
        assertTrue(previewService.contains("private static CargoTransferPreview loading("));
        assertTrue(previewService.contains("private static CargoTransferPreview unloading("));
    }
}
