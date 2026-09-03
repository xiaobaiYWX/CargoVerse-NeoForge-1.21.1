package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentTestBlockResourcesTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot();

    @Test
    void instrumentTestBlockHasOneCompleteResourceSet() throws Exception {
        Path assets = ROOT.resolve("src/main/resources/assets/cargoverse");
        Path loot = ROOT.resolve(
            "src/main/resources/data/cargoverse/loot_table/blocks/instrument_test_block.json");
        var variants = JsonParser.parseString(Files.readString(
            assets.resolve("blockstates/instrument_test_block.json")))
            .getAsJsonObject().getAsJsonObject("variants");
        assertEquals(4, variants.size());
        assertTrue(Files.isRegularFile(
            assets.resolve("models/block/instrument_test_block.json")));
        assertTrue(Files.isRegularFile(
            assets.resolve("models/item/instrument_test_block.json")));
        assertTrue(Files.isRegularFile(loot));
        assertTrue(Files.readString(assets.resolve("lang/zh_cn.json"))
            .contains("block.cargoverse.instrument_test_block"));
        assertTrue(Files.readString(assets.resolve("lang/en_us.json"))
            .contains("block.cargoverse.instrument_test_block"));
    }

    @Test
    void oldResolutionTestBlocksAreCompletelyRemoved() throws Exception {
        for (Path sourceRoot : java.util.List.of(
            ROOT.resolve("src/main"), ROOT.resolve("src/test"))) {
            try (var files = Files.walk(sourceRoot)) {
                assertFalse(files.filter(Files::isRegularFile)
                    .anyMatch(path -> path.getFileName().toString()
                        .contains("WorldUiResolutionTest")));
            }
        }
        String registrations = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/registry/ModBlocks.java"));
        assertFalse(registrations.contains("WORLD_UI_TEST_SCREEN"));
        assertFalse(registrations.contains("world_ui_test_screen"));
        assertTrue(registrations.contains("INSTRUMENT_TEST_BLOCK"));
    }

    @Test
    void previewRendererCallsTheReusableInstrumentComponent() throws Exception {
        String renderer = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/client/renderer/InstrumentTestRenderer.java"));
        String blockEntity = Files.readString(ROOT.resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/InstrumentTestBlockEntity.java"));
        assertTrue(renderer.contains("SplitFlapDisplay"));
        assertTrue(renderer.contains("PercentageMeter"));
        assertTrue(renderer.contains("PERCENTAGE.renderAnimated(context"));
        assertTrue(renderer.contains("DeltaIndicator"));
        assertTrue(renderer.contains("DELTA.renderAnimated(context"));
        assertTrue(renderer.contains("CompactPercentageBar"));
        assertTrue(renderer.contains("COMPACT_PERCENTAGE.render(context"));
        assertTrue(renderer.contains("IconMonitor"));
        assertTrue(renderer.contains("ICON_MONITOR.renderAnimated(context"));
        assertTrue(renderer.contains("COUNTER.renderAnimated(context"));
        assertTrue(renderer.contains("CODE.renderAnimated(context"));
        assertTrue(renderer.contains("CENTERED.render(context"));
        assertTrue(renderer.contains("MicroficheReader"));
        assertTrue(renderer.contains("MICROFICHE_READER.renderAnimated(context"));
        assertTrue(renderer.contains("LevelRenderer.getLightColor(clientLevel"));
        assertTrue(renderer.contains(".relative(blockEntity.getBlockState()"));
        assertTrue(renderer.contains(".getValue(InstrumentTestBlock.FACING)"));
        assertTrue(renderer.contains("blockEntity.getBlockPos().above()"));
        assertTrue(renderer.contains("displayLight, packedOverlay"));
        assertFalse(renderer.contains("LightTexture.FULL_BRIGHT"));
        assertTrue(renderer.contains("WorldUiButtonComponentRenderer.renderPlaced("));
        assertTrue(renderer.contains("InstrumentTestWorldUi.NORMAL_BUTTON"));
        assertTrue(renderer.contains("WorldUiToggleComponentRenderer.renderPlaced("));
        assertTrue(renderer.contains("InstrumentTestWorldUi.TOGGLE_SWITCH"));
        assertTrue(renderer.contains("WorldUiLargeButtonComponentRenderer.renderPlaced("));
        assertTrue(renderer.contains("InstrumentTestWorldUi.LARGE_BUTTONS"));
        assertTrue(blockEntity.contains("tag.putBoolean(\"ToggleOn\""));
        assertTrue(blockEntity.contains("ClientboundBlockEntityDataPacket.create(this)"));
        assertTrue(blockEntity.contains("boolean toggleSwitch()"));
    }
}
