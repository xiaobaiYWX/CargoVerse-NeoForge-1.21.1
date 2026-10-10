package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class WorldUiFrameworkArchitectureTest {
    @Test
    void frameworkIsIndependentFromScreenMenuAndExistingTerminals() throws Exception {
        Path javaRoot = Path.of("src/main/java/cn/or15/cargoverse");
        Path common = javaRoot.resolve("worldui");
        Path client = javaRoot.resolve("client/worldui");
        assertTrue(Files.isDirectory(common));
        assertTrue(Files.isDirectory(client));

        for (Path source : javaFiles(common, client)) {
            String content = Files.readString(source);
            assertFalse(content.contains("client.screen"), source.toString());
            assertFalse(content.contains("AbstractContainerScreen"), source.toString());
            assertFalse(content.contains("AbstractWidget"), source.toString());
            assertFalse(content.contains("AbstractContainerMenu"), source.toString());
            assertFalse(content.contains("MenuProvider"), source.toString());
        }

        try (Stream<Path> files = Files.walk(javaRoot)) {
            List<Path> integrations = files
                .filter(path -> path.toString().endsWith(".java"))
                .filter(path -> !path.startsWith(common))
                .filter(path -> !path.startsWith(client))
                .filter(path -> read(path).contains("cargoverse.worldui"))
                .toList();
            assertFalse(integrations.isEmpty());
            for (Path integration : integrations) {
                String relative = javaRoot.relativize(integration).toString();
                assertFalse(relative.contains("client\\screen\\"), relative);
                assertFalse(read(integration).contains("AbstractContainerScreen"), relative);
                assertFalse(read(integration).contains("AbstractContainerMenu"), relative);
            }
        }
    }

    @Test
    void serverDispatchRevalidatesWorldGeometryWithoutAnOpenMenu() throws Exception {
        String service = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/action/WorldUiInteractionService.java"));
        assertTrue(service.contains("player.distanceToSqr(blockHit.getLocation())"));
        assertTrue(service.contains("level.hasChunk("));
        assertTrue(service.contains("isWorldUiStructureValid()"));
        assertTrue(service.contains("player.getEyePosition()"));
        assertTrue(service.contains("player.getLookAngle()"));
        assertTrue(service.contains("WorldUiHitResolver.resolveRay("));
        assertTrue(service.contains("WorldUiInteractionService GLOBAL"));
        assertFalse(service.contains("containerMenu"));
        assertFalse(service.contains("PacketDistributor"));
        assertTrue(service.contains("SoundEvents.UI_BUTTON_CLICK"));
        assertFalse(service.contains("SoundEvents.VILLAGER_NO"));
        assertFalse(service.contains("displayClientMessage"));
    }

    @Test
    void sharedDecorationsHaveOneFrameworkOwnedRenderPipeline() throws Exception {
        String worldRenderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/WorldUiWorldRenderer.java"));
        String decorations = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/WorldUiSurfaceDecorationRenderer.java"));
        String terminalRenderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/renderer/ProductionLineTerminalRenderer.java"));
        assertTrue(worldRenderer.contains("WorldUiSurfaceDecorationRenderer.beforeContent("));
        assertTrue(worldRenderer.contains("WorldUiSurfaceDecorationRenderer.afterContent("));
        assertTrue(decorations.contains("WorldUiSurfaceBackgroundRenderer.render("));
        assertTrue(decorations.contains("WorldUiSurfaceBorderRenderer.render("));
        assertTrue(decorations.contains("WorldUiButtonPressRenderer.render("));
        assertTrue(decorations.contains("WorldUiInteractionOutlineRenderer.render("));
        assertFalse(terminalRenderer.contains("renderInteractionHighlight"));
        assertFalse(terminalRenderer.contains("WorldUiHitResolver"));
        assertFalse(terminalRenderer.contains("hoveredSurface"));
        assertFalse(terminalRenderer.contains("WorldUiSurfaceBackgroundRenderer"));
        assertFalse(terminalRenderer.contains("WorldUiSurfaceBorderRenderer"));

        Path borderRoot = Path.of(
            "src/main/resources/assets/cargoverse/textures/gui/world_ui/border");
        assertTrue(Files.isRegularFile(borderRoot.resolve("corner.png")));
        assertTrue(Files.isRegularFile(borderRoot.resolve("side.png")));
        var corner = ImageIO.read(borderRoot.resolve("corner.png").toFile());
        var side = ImageIO.read(borderRoot.resolve("side.png").toFile());
        assertNotNull(corner);
        assertNotNull(side);
        assertEquals(8, corner.getWidth());
        assertEquals(8, corner.getHeight());
        assertEquals(8, side.getWidth());
        assertEquals(8, side.getHeight());
    }

    @Test
    void physicalButtonsUseOneDeclarationAndFrameworkFeedback() throws Exception {
        String buttonSet = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/button/WorldUiButtonSet.java"));
        String interaction = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/action/WorldUiInteractionService.java"));
        String feedback = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/button/WorldUiButtonFeedbackService.java"));
        String packet = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/network/WorldUiButtonPressPacket.java"));
        String animation = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/button/WorldUiButtonAnimations.java"));

        assertTrue(buttonSet.contains("ButtonHandler<C>"));
        assertTrue(buttonSet.contains("WorldUiSurfaceDefinition.control("));
        assertTrue(interaction.contains("WorldUiButtonFeedbackService.broadcast("));
        assertTrue(feedback.contains("WorldUiButtonRegistry.GLOBAL.get(key)"));
        assertTrue(feedback.contains("sendToPlayersTrackingChunk"));
        assertTrue(packet.contains("WorldUiButtonKey key"));
        assertTrue(animation.contains("MAX_ENTRIES = 2048"));

        Path terminalRoot = Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/terminal");
        try (Stream<Path> files = Files.list(terminalRoot)) {
            for (Path path : files.filter(file -> file.getFileName().toString()
                .endsWith("WorldUi.java")).toList()) {
                String terminal = Files.readString(path);
                assertFalse(terminal.contains("WorldUiSurfaceDefinition.control("),
                    path.toString());
                assertFalse(terminal.contains("WorldUiActionRegistry.GLOBAL.register("),
                    path.toString());
            }
        }
        assertFalse(Files.readString(terminalRoot.resolve(
            "ProductionLineTerminalWorldUi.java")).contains("WorldUiButtonSet.builder("));
        assertTrue(Files.readString(terminalRoot.resolve(
            "WarehouseInformationCabinetWorldUi.java")).contains("WorldUiButtonSet.builder("));
    }

    @Test
    void defaultDisplayPaletteIsSharedWithOrdinaryGui() throws Exception {
        String decorations = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/WorldUiSurfaceDecorationRenderer.java"));
        String terminalRenderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/renderer/ProductionLineTerminalRenderer.java"));
        String uiSkin = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/screen/UiSkin.java"));
        String palette = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/gui/CargoUiPalette.java"));
        assertTrue(decorations.contains("WorldUiSurfaceBackgroundRenderer.render("));
        assertTrue(uiSkin.contains("CargoUiPalette.PANEL_BACKGROUND"));
        assertTrue(palette.contains("PANEL_BACKGROUND = 0xFF333333"));
        assertTrue(palette.contains("DEFAULT_TEXT = 0xFFEBD8B5"));
        assertFalse(terminalRenderer.contains("black_concrete.png"));
        String background = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/WorldUiSurfaceBackgroundRenderer.java"));
        assertTrue(background.contains("context.fillCanvas("));
        assertFalse(background.contains("drawNoise"));
        assertFalse(palette.contains("PANEL_NOISE_"));
        assertTrue(palette.contains("SELECTION_BACKGROUND = 0xFF2B5D8A"));
        assertFalse(background.contains("ResourceLocation"));
        assertFalse(Files.exists(Path.of(
            "src/main/resources/assets/cargoverse/textures/gui/world_ui/solid.png")));
    }

    @Test
    void surfaceRolesAreExplicitAtEveryDefinitionSite() throws Exception {
        Path mainRoot = Path.of("src/main/java");
        Path definition = mainRoot.resolve(
            "cn/or15/cargoverse/worldui/WorldUiSurfaceDefinition.java");
        try (Stream<Path> files = Files.walk(mainRoot)) {
            List<Path> implicitDefinitions = files
                .filter(path -> path.toString().endsWith(".java"))
                .filter(path -> !path.equals(definition))
                .filter(path -> read(path).contains("new WorldUiSurfaceDefinition("))
                .toList();
            assertTrue(implicitDefinitions.isEmpty(), implicitDefinitions.toString());
        }
        String source = Files.readString(definition);
        assertTrue(source.contains("static WorldUiSurfaceDefinition display("));
        assertTrue(source.contains("static WorldUiSurfaceDefinition control("));
    }

    @Test
    void registrationIsCentralizedInsteadOfHiddenInConstructors() throws Exception {
        String commonBootstrap = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/WorldUiBootstrap.java"));
        String clientBootstrap = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/WorldUiClientBootstrap.java"));
        String mod = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/CargoVerseMod.java"));
        String client = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        String block = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/block/ProductionLineTerminalBlock.java"));
        String blockEntity = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/blockentity/ProductionLineTerminalBlockEntity.java"));
        assertTrue(commonBootstrap.contains("ProductionLineTerminalWorldUi.bootstrap()"));
        assertTrue(commonBootstrap.contains("InstrumentTestWorldUi.bootstrap()"));
        assertTrue(clientBootstrap.contains("registerWorldUiRenderer()"));
        assertFalse(clientBootstrap.contains("InstrumentTestWorldUi.bootstrap()"));
        assertTrue(mod.contains("WorldUiBootstrap.bootstrap()"));
        assertTrue(client.contains("WorldUiClientBootstrap.bootstrap()"));
        assertFalse(block.contains("ProductionLineTerminalWorldUi.bootstrap()"));
        assertFalse(block.contains("new WorldUiInteractionService("));
        assertFalse(block.contains("WorldUiInteractionService.GLOBAL.dispatch("));
        assertFalse(blockEntity.contains("ProductionLineTerminalWorldUi.bootstrap()"));
    }

    @Test
    void packagedControlModelsHaveOneClientRegistrationCatalog() throws Exception {
        String catalog = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/control/WorldUiControlComponents.java"));
        String client = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        assertTrue(catalog.contains("WorldUiButtonComponents.modelLocations()"));
        assertTrue(catalog.contains("WorldUiSliderComponents.modelLocations()"));
        assertTrue(catalog.contains("LinkedHashSet<ResourceLocation>"));
        assertTrue(client.contains("WorldUiControlComponents.modelLocations()"));
        assertFalse(client.contains("WorldUiButtonComponents.modelLocations()"));
        assertFalse(client.contains("WorldUiSliderComponents.modelLocations()"));
    }

    @Test
    void terminalRenderersUseTheStandardGlobalEntryPointAndSharedTheme() throws Exception {
        String terminalRenderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/renderer/ProductionLineTerminalRenderer.java"));
        String terminalDisplays = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/gui/terminal/ProductionLineTerminalMainDisplay.java"))
            + Files.readString(Path.of(
                "src/main/java/cn/or15/cargoverse/client/gui/terminal/ProductionLineTerminalSlotDisplay.java"));
        assertTrue(terminalRenderer.contains("WorldUiWorldRenderer.render("));
        assertFalse(terminalRenderer.contains("WorldUiDefinitionRegistry.GLOBAL"));
        assertTrue(terminalDisplays.contains("CargoUiPalette."));
        assertTrue(terminalDisplays.contains("WorldUiRenderLayers."));
        assertFalse(terminalRenderer.contains("0xFF"));
        assertTrue(terminalRenderer.contains("MAIN_DISPLAY.render(context, state)"));
        assertTrue(terminalRenderer.contains("SLOT_DISPLAY.render(context, state)"));
    }

    @Test
    void surfacesUseEnvironmentLightUnlessAnInstrumentExplicitlyGlows() throws Exception {
        Path clientRoot = Path.of("src/main/java/cn/or15/cargoverse/client");
        for (String renderer : List.of(
            "renderer/ProductionLineTerminalRenderer.java",
            "renderer/TradePointInformationCabinetRenderer.java")) {
            String source = Files.readString(clientRoot.resolve(renderer));
            assertFalse(source.contains("LightTexture.FULL_BRIGHT"), renderer);
            assertTrue(source.contains("packedLight, packedOverlay"), renderer);
        }
        String instrumentTest = Files.readString(clientRoot.resolve(
            "renderer/InstrumentTestRenderer.java"));
        assertFalse(instrumentTest.contains("LightTexture.FULL_BRIGHT"));
        assertTrue(instrumentTest.contains("LevelRenderer.getLightColor"));
        assertTrue(instrumentTest.contains("displayLight, packedOverlay"));

        String context = Files.readString(clientRoot.resolve(
            "worldui/WorldUiRenderContext.java"));
        assertTrue(context.contains("drawEmissiveTexture("));
        assertTrue(context.contains("drawEmissiveTextureRegion("));
        assertTrue(context.contains("drawEmissiveText("));
        assertTrue(context.contains("RenderType.entityTranslucent(WHITE_TEXTURE)"));
        assertFalse(context.contains("RenderType.debugQuads()"));

        String iconMonitor = Files.readString(clientRoot.resolve(
            "gui/instrument/IconMonitor.java"));
        String textureRenderer = Files.readString(clientRoot.resolve(
            "gui/instrument/InstrumentTextureRenderer.java"));
        String glowBar = Files.readString(clientRoot.resolve(
            "gui/instrument/CompactPercentageBar.java"));
        String statusLight = Files.readString(clientRoot.resolve(
            "gui/instrument/StatusLight.java"));
        assertTrue(iconMonitor.contains("InstrumentTextureRenderer.drawWorldFragment"));
        assertTrue(iconMonitor.contains("clip, outward, tint, true"));
        assertTrue(textureRenderer.contains("drawEmissiveTextureRegion("));
        assertTrue(glowBar.contains("drawEmissiveText("));
        assertTrue(statusLight.contains("state == State.OFF"));
        assertTrue(statusLight.contains("drawEmissiveTexture("));
    }

    private static List<Path> javaFiles(Path... roots) throws Exception {
        try (Stream<Path> files = Stream.of(roots)
            .flatMap(root -> {
                try {
                    return Files.walk(root);
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            })) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    private static String read(Path path) {
        try {
            return Files.readString(path);
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }
}
