package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoContainerTerminalArchitectureTest {
    @Test
    void assemblyUsePanelOnlyShowsContainerManufacturingDetails() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String panel = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/CargoSpawnerUsePanel.java"));
        String layout = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/CargoSpawnerScreenLayout.java"));
        String chinese = Files.readString(root.resolve(
            "src/main/resources/assets/cargoverse/lang/zh_cn.json"));

        assertTrue(panel.contains("formatMultiplier(info.mass()) + \" Kpg\""));
        assertFalse(panel.contains("detail.cargo_good"));
        assertFalse(panel.contains("detail.affixes"));
        assertFalse(panel.contains("detail.market_delta"));
        assertTrue(layout.contains("CARGO_PREVIEW_Y_OFFSET = -8"));
        assertTrue(chinese.contains("\"空柜质量：%s\""));
        assertFalse(chinese.contains("screen.cargoverse.cargo_assembly_terminal.detail.cargo_good"));
        assertFalse(chinese.contains("screen.cargoverse.cargo_assembly_terminal.detail.affixes"));
        assertFalse(chinese.contains("screen.cargoverse.cargo_assembly_terminal.detail.market_delta"));
    }

    @Test
    void assemblyAndMachineryTerminalsHaveDistinctResourceIdsAndResponsibilities() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        Path javaRoot = root.resolve("src/main/java/cn/or15/cargoverse");
        String blocks = Files.readString(javaRoot.resolve("registry/ModBlocks.java"));
        String items = Files.readString(javaRoot.resolve("registry/ModItems.java"));
        String blockEntities = Files.readString(javaRoot.resolve("registry/ModBlockEntities.java"));
        String menus = Files.readString(javaRoot.resolve("registry/ModMenus.java"));

        assertTrue(blocks.contains("BLOCKS.register(\"cargo_assembly_terminal\""));
        assertTrue(blocks.contains("BLOCKS.register(\"cargo_machinery_terminal\""));
        assertTrue(items.contains("registerBlockItem(\"cargo_assembly_terminal\""));
        assertTrue(items.contains("registerBlockItem(\"cargo_machinery_terminal\""));
        assertTrue(blockEntities.contains("BLOCK_ENTITY_TYPES.register(\n            \"cargo_assembly_terminal\""));
        assertTrue(menus.contains("MENUS.register(\"cargo_assembly_terminal\""));
        assertFalse(blockEntities.contains("CARGO_MACHINERY_TERMINAL"));
        assertFalse(menus.contains("CARGO_MACHINERY_TERMINAL"));

        String registries = blocks + items + blockEntities + menus;
        assertFalse(registries.contains("BUY_TERMINAL"));
        assertFalse(registries.contains("\"buy_terminal\""));
    }

    @Test
    void terminalAssetsUseTheNewIdsWithoutAnOldIdAlias() {
        Path assets = CargoVerseTestKit.projectRoot().resolve("src/main/resources/assets/cargoverse");
        assertTrue(Files.isRegularFile(assets.resolve("blockstates/cargo_assembly_terminal.json")));
        assertTrue(Files.isRegularFile(assets.resolve("models/block/cargo_assembly_terminal.json")));
        assertTrue(Files.isRegularFile(assets.resolve("models/item/cargo_assembly_terminal.json")));
        assertTrue(Files.isRegularFile(assets.resolve("blockstates/cargo_machinery_terminal.json")));
        assertTrue(Files.isRegularFile(assets.resolve("models/block/cargo_machinery_terminal.json")));
        assertTrue(Files.isRegularFile(assets.resolve("models/item/cargo_machinery_terminal.json")));
        assertFalse(Files.exists(assets.resolve("blockstates/buy_terminal.json")));
        assertFalse(Files.exists(assets.resolve("models/block/buy_terminal.json")));
        assertFalse(Files.exists(assets.resolve("models/item/buy_terminal.json")));
        assertFalse(Files.exists(assets.resolve("textures/gui/buy_terminal")));
    }
}
