package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstrumentComponentArchitectureTest {
    private static final Path COMPONENT = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/SplitFlapDisplay.java");
    private static final Path PERCENTAGE_METER = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/PercentageMeter.java");
    private static final Path DELTA_INDICATOR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/DeltaIndicator.java");
    private static final Path STATUS_LIGHT = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/StatusLight.java");
    private static final Path PREVIEW_RENDERER = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/renderer/InstrumentTestRenderer.java");
    private static final Path PRODUCTION_LINE_DISPLAY = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/terminal/ProductionLineTerminalMainDisplay.java");
    private static final Path PRODUCTION_LINE_SLOTS = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/terminal/ProductionLineTerminalSlotDisplay.java");
    private static final Path WORLD_RENDER_CONTEXT = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/worldui/WorldUiRenderContext.java");
    private static final Path INSTRUMENT_TEXTURES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentTextures.java");
    private static final Path INSTRUMENT_PERCENTAGES = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentPercentages.java");
    private static final Path INSTRUMENT_SHADER_COLOR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentShaderColor.java");
    private static final Path INSTRUMENT_LAYOUT = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentLayout.java");
    private static final Path COMPACT_PERCENTAGE_BAR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/CompactPercentageBar.java");
    private static final Path ICON_MONITOR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/IconMonitor.java");

    @Test
    void splitFlapDisplayOwnsAssemblyAndSupportsBothRenderTargets() throws Exception {
        String source = Files.readString(COMPONENT);
        assertTrue(source.contains("render(GuiGraphics graphics"));
        assertTrue(source.contains("render(WorldUiRenderContext context"));
        assertTrue(source.contains("drawGuiTile(graphics, MIDDLE"));
        assertTrue(source.contains("drawWorldTile(context, MIDDLE"));
        assertTrue(source.contains("displayedCharacters(String value)"));
        assertTrue(source.contains("SplitFlapFrameRenderer.renderGui"));
        assertTrue(source.contains("SplitFlapFrameRenderer.renderWorld"));
    }

    @Test
    void animatedInstrumentsUseTheSharedBoundedStateCache() throws Exception {
        String source = Files.readString(PREVIEW_RENDERER);
        assertTrue(source.contains("InstrumentStateCache<"));
        assertTrue(source.contains(".stateFor(state.animationKey())"));
        assertFalse(source.contains("LinkedHashMap"));
    }

    @Test
    void percentageMeterSupportsBothTargetsAndReusesSplitFlapAnimation() throws Exception {
        String source = Files.readString(PERCENTAGE_METER);
        assertTrue(source.contains("render(GuiGraphics graphics"));
        assertTrue(source.contains("render(WorldUiRenderContext context"));
        assertTrue(source.contains("SplitFlapDisplay DIGITS"));
        assertTrue(source.contains("DIGITS.animatedFrames"));
    }

    @Test
    void deltaIndicatorComposesSlotsAndUsesFrameworkPointerRotation() throws Exception {
        String source = Files.readString(DELTA_INDICATOR);
        assertTrue(source.contains("render(GuiGraphics graphics"));
        assertTrue(source.contains("render(WorldUiRenderContext context"));
        assertTrue(source.contains("drawTextureRotatedAround"));
        assertTrue(source.contains("characters.animatedFrames"));
        assertTrue(source.contains("fitUnit(unit)"));
        assertFalse(source.contains("VertexConsumer"));
        assertTrue(Files.readString(WORLD_RENDER_CONTEXT)
            .contains("drawTextureRotatedAround(ResourceLocation texture"));
    }

    @Test
    void statusLightSupportsBothTargetsAndCentralizesActiveFlicker() throws Exception {
        String source = Files.readString(STATUS_LIGHT);
        assertTrue(source.contains("render(GuiGraphics graphics"));
        assertTrue(source.contains("render(WorldUiRenderContext context"));
        assertTrue(source.contains("InstrumentFlicker.color"));
        assertTrue(source.contains("state == State.OFF"));
        assertTrue(source.contains("Component.empty()"));
    }

    @Test
    void instrumentsShareResourcePercentageAndShaderInfrastructure() throws Exception {
        String textures = Files.readString(INSTRUMENT_TEXTURES);
        String percentages = Files.readString(INSTRUMENT_PERCENTAGES);
        String shaderColor = Files.readString(INSTRUMENT_SHADER_COLOR);
        String meter = Files.readString(PERCENTAGE_METER);
        String compactBar = Files.readString(COMPACT_PERCENTAGE_BAR);
        String layout = Files.readString(INSTRUMENT_LAYOUT);
        String iconMonitor = Files.readString(ICON_MONITOR);

        assertTrue(textures.contains("textures/gui/instruments/"));
        assertFalse(meter.contains("textures/gui/instruments/"));
        assertFalse(compactBar.contains("textures/gui/instruments/"));
        assertTrue(percentages.contains("filledSegments(double normalizedValue"));
        assertTrue(meter.contains("InstrumentPercentages.filledSegments"));
        assertTrue(compactBar.contains("InstrumentPercentages.filledSegments"));
        assertTrue(shaderColor.contains("RenderSystem.setShaderColor"));
        assertTrue(layout.contains("InstrumentShaderColor.apply"));
        assertTrue(layout.contains("InstrumentShaderColor.reset"));
        assertTrue(iconMonitor.contains("InstrumentShaderColor.apply"));
        assertTrue(iconMonitor.contains("InstrumentShaderColor.reset"));
        assertFalse(layout.contains("RenderSystem.setShaderColor"));
        assertFalse(iconMonitor.contains("RenderSystem.setShaderColor"));
    }

    @Test
    void productionLineMainDisplayComposesSharedInstruments() throws Exception {
        String source = Files.readString(PRODUCTION_LINE_DISPLAY);
        assertTrue(source.contains("new SplitFlapDisplay("));
        assertTrue(source.contains("new IconMonitor()"));
        assertTrue(source.contains("InstrumentStateCache<"));
        assertTrue(source.contains("INPUT_PAGE_SECONDS = 3L"));
        assertTrue(source.contains("INPUTS_PER_PAGE = 3"));
    }

    @Test
    void productionLineSlotDisplayUsesFivePriorityOrderedSplitFlaps() throws Exception {
        String source = Files.readString(PRODUCTION_LINE_SLOTS);
        assertTrue(source.contains("NAME_SLOTS = 7"));
        assertTrue(source.contains("new SplitFlapDisplay("));
        assertTrue(source.contains("new StatusLight()"));
        assertTrue(source.contains("StatusLight.State.GREEN"));
        assertTrue(source.contains("StatusLight.State.YELLOW"));
        assertTrue(source.contains("TradePointProductionLayout.SLOT_COUNT"));
        assertTrue(source.contains("InstrumentStateCache<"));
        assertFalse(source.contains("空槽位"));
        assertFalse(source.contains("SELECTION_BACKGROUND"));
        assertFalse(source.contains("CONTENT_BACKDROP"));
    }
}
