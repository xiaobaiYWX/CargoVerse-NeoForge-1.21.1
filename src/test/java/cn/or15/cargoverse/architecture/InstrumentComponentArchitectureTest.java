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
    private static final Path INSTRUMENT_TEXTURE_RENDERER = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentTextureRenderer.java");
    private static final Path INSTRUMENT_LAYOUT = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/InstrumentLayout.java");
    private static final Path COMPACT_PERCENTAGE_BAR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/CompactPercentageBar.java");
    private static final Path ICON_MONITOR = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/IconMonitor.java");
    private static final Path MICROFICHE_READER = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/MicroficheReader.java");
    private static final Path MICROFICHE_FRAME_RENDERER = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/MicroficheFrameRenderer.java");
    private static final Path HOLOGRAPHIC_PROJECTION = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/gui/instrument/HolographicProjection.java");
    private static final Path CLIENT_BOOTSTRAP = CargoVerseTestKit.projectRoot().resolve(
        "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java");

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
        assertTrue(source.contains("new MicroficheReader("));
        assertTrue(source.contains("MICROFICHE_READER.renderAnimated(context"));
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
    void microficheReaderOwnsItsFrameAndSupportsBothRenderTargets() throws Exception {
        String source = Files.readString(MICROFICHE_READER);
        String frame = Files.readString(MICROFICHE_FRAME_RENDERER);
        assertTrue(source.contains("render(GuiGraphics graphics"));
        assertTrue(source.contains("render(WorldUiRenderContext context"));
        assertTrue(frame.contains("InstrumentTextures.resolve(\"microfiche_reader\""));
        assertTrue(source.contains("BACKGROUND_COLOR = 0xFFCDCCAB"));
        assertTrue(source.contains("CONTENT_COLOR = 0xFF000000"));
        assertTrue(frame.contains("horizontalTiles(bounds)"));
        assertTrue(frame.contains("verticalTiles(bounds)"));
        assertTrue(source.contains("MicroficheFrameRenderer.drawGui"));
        assertTrue(source.contains("MicroficheFrameRenderer.drawWorld"));
        assertTrue(source.contains("createAnimationState()"));
        assertTrue(source.contains("InstrumentFlicker.color"));
        assertTrue(source.contains("InstrumentTextureRenderer.drawGuiFragment"));
        assertTrue(source.contains("InstrumentTextureRenderer.drawWorldFragment"));
        assertTrue(source.contains("backgroundBands(viewport)"));
        assertTrue(source.contains("LINE_ADVANCE = 8.0D"));
        assertTrue(source.contains("ICON_COLOR = 0xFFFFFFFF"));
        assertFalse(source.contains("InstrumentFlicker.opacity"));
        assertFalse(source.contains("drawEmissive"));
    }

    @Test
    void holographicProjectionOwnsItsBaseAndFullDepthFlickeringMiniature()
        throws Exception {
        String source = Files.readString(HOLOGRAPHIC_PROJECTION);
        String preview = Files.readString(PREVIEW_RENDERER);
        String bootstrap = Files.readString(CLIENT_BOOTSTRAP);
        assertTrue(source.contains("PartialModel"));
        assertTrue(source.contains("CachedBuffers.partial"));
        assertTrue(source.contains("InstrumentFlicker.light"));
        assertTrue(source.contains("renderSingleBlock"));
        assertTrue(source.contains("record Settings(float modelScale"));
        assertTrue(source.contains("snapshot.sizeX() * 0.5D"));
        assertTrue(source.contains("snapshot.sizeZ() * 0.5D"));
        assertTrue(source.contains("InstrumentInfo info"));
        assertTrue(source.contains("renderHoverFeedback("));
        assertTrue(source.contains("InstrumentHoverHud.offer"));
        assertFalse(source.contains("WorldUiRenderContext"));
        assertTrue(bootstrap.contains(
            "HolographicProjection.BASE_MODEL"));
        assertTrue(bootstrap.contains(
            "ModelResourceLocation.standalone("));
        assertTrue(preview.contains("HOLOGRAPHIC_PROJECTION.render"));
    }

    @Test
    void instrumentsShareResourcePercentageAndShaderInfrastructure() throws Exception {
        String textures = Files.readString(INSTRUMENT_TEXTURES);
        String percentages = Files.readString(INSTRUMENT_PERCENTAGES);
        String shaderColor = Files.readString(INSTRUMENT_SHADER_COLOR);
        String textureRenderer = Files.readString(INSTRUMENT_TEXTURE_RENDERER);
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
        assertTrue(textureRenderer.contains("InstrumentTextureFragment.clip"));
        assertTrue(textureRenderer.contains("InstrumentShaderColor.apply"));
        assertTrue(textureRenderer.contains("InstrumentShaderColor.reset"));
        assertTrue(iconMonitor.contains("InstrumentTextureRenderer.fitAspect"));
        assertTrue(iconMonitor.contains("InstrumentTextureRenderer.drawGuiFragment"));
        assertTrue(layout.contains("InstrumentShaderColor.apply"));
        assertTrue(layout.contains("InstrumentShaderColor.reset"));
        assertFalse(layout.contains("RenderSystem.setShaderColor"));
        assertFalse(iconMonitor.contains("RenderSystem.setShaderColor"));
        assertFalse(iconMonitor.contains("InstrumentShaderColor.apply"));
        assertFalse(iconMonitor.contains("InstrumentShaderColor.reset"));
    }

    @Test
    void productionLineMainDisplayComposesSharedInstruments() throws Exception {
        String source = Files.readString(PRODUCTION_LINE_DISPLAY);
        assertTrue(source.contains("new SplitFlapDisplay("));
        assertTrue(source.contains("new IconMonitor("));
        assertTrue(source.contains("InstrumentInfo.localized("));
        assertTrue(source.contains("InstrumentStateCache<"));
        assertTrue(source.contains("INPUT_PAGE_SECONDS = 3L"));
        assertTrue(source.contains("INPUTS_PER_PAGE = 3"));
    }

    @Test
    void productionLineSlotDisplayUsesFivePriorityOrderedSplitFlaps() throws Exception {
        String source = Files.readString(PRODUCTION_LINE_SLOTS);
        assertTrue(source.contains("NAME_SLOTS = 7"));
        assertTrue(source.contains("new SplitFlapDisplay("));
        assertTrue(source.contains("new StatusLight("));
        assertTrue(source.contains("InstrumentInfo.localized("));
        assertTrue(source.contains("StatusLight.State.GREEN"));
        assertTrue(source.contains("StatusLight.State.YELLOW"));
        assertTrue(source.contains("ProductionLineTerminalBlockEntity.SLOT_COUNT"));
        assertTrue(source.contains("InstrumentStateCache<"));
        assertFalse(source.contains("空槽位"));
        assertFalse(source.contains("SELECTION_BACKGROUND"));
        assertFalse(source.contains("CONTENT_BACKDROP"));
    }

    @Test
    void everySurfaceInstrumentOwnsHoverFeedbackInItsWorldRenderer()
        throws Exception {
        for (Path component : java.util.List.of(
            COMPONENT, PERCENTAGE_METER, DELTA_INDICATOR,
            COMPACT_PERCENTAGE_BAR, ICON_MONITOR, MICROFICHE_READER,
            STATUS_LIGHT)) {
            String source = Files.readString(component);
            assertTrue(source.contains("InstrumentInfo info"),
                () -> component.getFileName() + " does not own instrument information");
            assertTrue(source.contains("InstrumentHoverFeedback.render(context"),
                () -> component.getFileName() + " does not own hover feedback");
        }
    }
}
