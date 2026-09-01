package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiSliderComponentResourcesTest {
    private static final Path ROOT = Path.of("src/main/resources/assets/cargoverse");

    @Test
    void sliderModelsAndOriginalTextureArePackaged() throws Exception {
        Path track = ROOT.resolve("models/block/world_ui/slider/track.json");
        Path slider = ROOT.resolve("models/block/world_ui/slider/slider.json");
        Path texture = ROOT.resolve("textures/block/world_ui/slider/slider.png");

        assertTrue(Files.isRegularFile(track));
        assertTrue(Files.isRegularFile(slider));
        assertTrue(Files.isRegularFile(texture));
        assertTrue(Files.readString(track).contains("[16, 0.5, 1.5]"));
        assertTrue(Files.readString(slider).contains("[14, 0, 0.5]"));
        var image = ImageIO.read(texture.toFile());
        assertEquals(16, image.getWidth());
        assertEquals(16, image.getHeight());
    }

    @Test
    void testFixtureUsesPackagedSliderAndTrustedDragPackets() throws Exception {
        String fixture = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/test/InstrumentTestWorldUi.java"));
        String client = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/slider/WorldUiSliderDragController.java"));
        String server = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/slider/WorldUiSliderSessionService.java"));
        String renderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/slider/WorldUiSliderComponentRenderer.java"));
        String instance = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/slider/WorldUiSliderInstance.java"));

        assertTrue(fixture.contains("WorldUiSliderComponents.HORIZONTAL.instance("));
        assertTrue(client.contains("keyUse.isDown()"));
        assertTrue(client.contains("mouseHandler.xpos()"));
        assertTrue(client.contains("InteractionKeyMappingTriggered"));
        assertTrue(client.contains("event.isUseItem()"));
        assertTrue(client.contains("event.setCanceled(true)"));
        assertTrue(server.contains("player.distanceToSqr"));
        assertTrue(server.contains("controller.isWorldUiStructureValid()"));
        assertTrue(server.contains("instance().valueAt(normalized)"));
        assertTrue(instance.contains("SurfaceAnchor place("));
        assertTrue(instance.contains("WorldUiSliderPlacement.place("));
        assertTrue(renderer.contains("public static void renderPlaced("));
        assertTrue(renderer.contains("WorldUiSliderPlacementTransform.apply("));
        assertTrue(renderer.contains("private static void render("));
    }

    @Test
    void everySliderConsumerUsesTheComponentPlacementPipeline()
        throws Exception {
        for (String path : new String[] {
            "src/main/java/cn/or15/cargoverse/client/renderer/CargoUnloaderRenderer.java",
            "src/main/java/cn/or15/cargoverse/client/renderer/ContainerLoaderRenderer.java",
            "src/main/java/cn/or15/cargoverse/client/renderer/InstrumentTestRenderer.java"
        }) {
            String source = Files.readString(Path.of(path));
            assertTrue(source.contains(
                "WorldUiSliderComponentRenderer.renderPlaced("), path);
            assertTrue(!source.contains(
                "WorldUiSliderComponentRenderer.render("), path);
        }
        for (String path : new String[] {
            "src/main/java/cn/or15/cargoverse/worldui/terminal/CargoUnloaderSurfaces.java",
            "src/main/java/cn/or15/cargoverse/worldui/terminal/ContainerLoaderSurfaces.java",
            "src/main/java/cn/or15/cargoverse/blockentity/InstrumentTestBlockEntity.java"
        }) {
            String source = Files.readString(Path.of(path));
            assertTrue(source.contains("AMOUNT_SLIDER.place(")
                || source.contains("SLIDER.place("), path);
        }
    }
}
