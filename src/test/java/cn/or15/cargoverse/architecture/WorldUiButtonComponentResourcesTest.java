package cn.or15.cargoverse.architecture;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldUiButtonComponentResourcesTest {
    private static final Path ROOT = Path.of(
        "src/main/resources/assets/cargoverse");

    @Test
    void normalButtonKeepsAuthoredModelAndTextureDimensions() throws Exception {
        Path modelPath = ROOT.resolve(
            "models/block/world_ui/button/normal.json");
        var model = JsonParser.parseString(Files.readString(modelPath))
            .getAsJsonObject();
        assertEquals("cargoverse:block/world_ui/button/normal",
            model.getAsJsonObject("textures").get("0").getAsString());
        var element = model.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(6.5D, element.getAsJsonArray("from").get(0).getAsDouble());
        assertEquals(0.0D, element.getAsJsonArray("from").get(1).getAsDouble());
        assertEquals(7.0D, element.getAsJsonArray("from").get(2).getAsDouble());
        assertEquals(9.5D, element.getAsJsonArray("to").get(0).getAsDouble());
        assertEquals(1.0D, element.getAsJsonArray("to").get(1).getAsDouble());
        assertEquals(9.0D, element.getAsJsonArray("to").get(2).getAsDouble());

        var texture = ImageIO.read(ROOT.resolve(
            "textures/block/world_ui/button/normal.png").toFile());
        assertNotNull(texture);
        assertEquals(16, texture.getWidth());
        assertEquals(16, texture.getHeight());
    }

    @Test
    void toggleSwitchKeepsSplitModelsPivotAndTexture() throws Exception {
        Path modelRoot = ROOT.resolve(
            "models/block/world_ui/button/toggle_switch");
        var base = JsonParser.parseString(Files.readString(
            modelRoot.resolve("base.json"))).getAsJsonObject();
        var handle = JsonParser.parseString(Files.readString(
            modelRoot.resolve("handle.json"))).getAsJsonObject();
        assertEquals(2, base.getAsJsonArray("elements").size());
        var lever = handle.getAsJsonArray("elements").get(0).getAsJsonObject();
        var rotation = lever.getAsJsonObject("rotation");
        assertEquals("x", rotation.get("axis").getAsString());
        assertEquals(-22.5D, rotation.get("angle").getAsDouble());
        assertEquals(8.0D, rotation.getAsJsonArray("origin").get(0).getAsDouble());
        assertEquals(1.0D, rotation.getAsJsonArray("origin").get(1).getAsDouble());
        assertEquals(9.0D, rotation.getAsJsonArray("origin").get(2).getAsDouble());
        var texture = ImageIO.read(ROOT.resolve(
            "textures/block/world_ui/button/toggle_switch.png").toFile());
        assertNotNull(texture);
        assertEquals(16, texture.getWidth());
        assertEquals(16, texture.getHeight());
    }

    @Test
    void largeButtonKeepsFourAuthoredColorVariants() throws Exception {
        Path modelRoot = ROOT.resolve(
            "models/block/world_ui/button/large_button");
        var template = JsonParser.parseString(Files.readString(
            modelRoot.resolve("template.json"))).getAsJsonObject();
        var element = template.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(6.0D, element.getAsJsonArray("from").get(0).getAsDouble());
        assertEquals(7.0D, element.getAsJsonArray("from").get(2).getAsDouble());
        assertEquals(10.0D, element.getAsJsonArray("to").get(0).getAsDouble());
        assertEquals(1.0D, element.getAsJsonArray("to").get(1).getAsDouble());
        assertEquals(10.0D, element.getAsJsonArray("to").get(2).getAsDouble());
        for (String color : java.util.List.of("grey", "green", "yellow", "red")) {
            var model = JsonParser.parseString(Files.readString(
                modelRoot.resolve(color + ".json"))).getAsJsonObject();
            assertEquals("cargoverse:block/world_ui/button/large_button/template",
                model.get("parent").getAsString());
            assertEquals("cargoverse:block/world_ui/button/large_button_" + color,
                model.getAsJsonObject("textures").get("button").getAsString());
            var texture = ImageIO.read(ROOT.resolve(
                "textures/block/world_ui/button/large_button_" + color + ".png")
                .toFile());
            assertNotNull(texture);
            assertEquals(16, texture.getWidth());
            assertEquals(16, texture.getHeight());
        }
    }

    @Test
    void componentOwnsModelBindingAndClientAnimationRendering() throws Exception {
        String component = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/button/WorldUiButtonComponent.java"));
        String catalog = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/button/WorldUiButtonComponents.java"));
        String renderer = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/client/worldui/button/WorldUiButtonComponentRenderer.java"));
        String instance = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/button/WorldUiButtonInstance.java"));
        String fixture = Files.readString(Path.of(
            "src/main/java/cn/or15/cargoverse/worldui/test/InstrumentTestWorldUi.java"));
        assertTrue(component.contains("WorldUiButtonSet.Builder<C> install("));
        assertTrue(component.contains("WorldUiButtonInstance instance("));
        assertTrue(component.contains("SurfaceAnchor place("));
        assertTrue(component.contains("WorldUiButtonModelFrame modelFrame"));
        assertTrue(instance.contains("this.component.install("));
        assertTrue(instance.contains("this.component.place("));
        assertFalse(instance.contains("SurfaceAnchor anchor("));
        assertTrue(catalog.contains("WorldUiDirectionalButtonComponent NORMAL"));
        assertTrue(catalog.contains("NORMAL.component()"));
        assertTrue(catalog.contains("WorldUiToggleComponent TOGGLE_SWITCH"));
        assertTrue(catalog.contains("WorldUiLargeButtonComponent LARGE_BUTTON"));
        assertTrue(catalog.contains("List<ResourceLocation> modelLocations()"));
        assertTrue(catalog.contains("new WorldUiButtonAnimationSpec(0.04D, 0.08D, 1.0D)"));
        assertTrue(renderer.contains("component.localPressDirection()"));
        assertTrue(renderer.contains("instance.direction()"));
        assertTrue(renderer.contains("Axis.YP.rotationDegrees("));
        assertTrue(renderer.contains("WorldUiButtonPlacementTransform.apply("));
        assertTrue(renderer.contains("private static float render("));
        assertTrue(renderer.contains("public static float renderPlaced("));
        assertFalse(renderer.contains("render(WorldUiButtonComponent component"));
        assertTrue(renderer.contains("PartialModel::of"));
        assertTrue(fixture.contains("WorldUiButtonComponents.NORMAL.instance("));
        assertTrue(fixture.contains("WorldUiButtonDirection.UP"));
        assertTrue(fixture.contains("NORMAL_BUTTON.install("));
        assertTrue(fixture.contains("WorldUiButtonComponents.TOGGLE_SWITCH.instance("));
        assertTrue(fixture.contains("TOGGLE_SWITCH.install("));
        assertTrue(fixture.contains("WorldUiButtonComponents.LARGE_BUTTON"));
        assertTrue(fixture.contains("preview.instance().install("));
    }

    @Test
    void businessCodeCannotAssembleLowLevelPhysicalButtons() throws Exception {
        Path javaRoot = Path.of("src/main/java/cn/or15/cargoverse");
        try (var files = Files.walk(javaRoot)) {
            for (Path path : files.filter(Files::isRegularFile)
                .filter(file -> file.toString().endsWith(".java"))
                .filter(file -> !file.startsWith(javaRoot.resolve("worldui/button")))
                .toList()) {
                assertFalse(Files.readString(path).contains(".button("),
                    () -> "business code bypasses button components: " + path);
            }
        }
    }

    @Test
    void everyPhysicalButtonTerminalUsesTheSinglePlacementPipeline()
        throws Exception {
        Path javaRoot = Path.of("src/main/java/cn/or15/cargoverse");
        for (String renderer : java.util.List.of(
            "CargoUnloaderRenderer.java", "ContainerLoaderRenderer.java",
            "InstrumentTestRenderer.java", "ProductionLineTerminalRenderer.java",
            "WarehouseInformationCabinetRenderer.java")) {
            Path path = javaRoot.resolve("client/renderer").resolve(renderer);
            String source = Files.readString(path);
            assertTrue(source.contains("renderPlaced("),
                () -> "renderer bypasses packaged placement: " + path);
            for (String componentRenderer : java.util.List.of(
                "WorldUiButtonComponentRenderer",
                "WorldUiLargeButtonComponentRenderer",
                "WorldUiToggleComponentRenderer")) {
                assertFalse(source.contains(componentRenderer + ".render("),
                    () -> "renderer uses legacy local-pose rendering: " + path);
            }
        }
        for (String layout : java.util.List.of(
            "CargoUnloaderSurfaces.java", "ContainerLoaderSurfaces.java",
            "ProductionLineTerminalSurfaces.java",
            "WarehouseInformationCabinetSurfaces.java")) {
            Path path = javaRoot.resolve("worldui/terminal").resolve(layout);
            String source = Files.readString(path);
            assertTrue(source.contains(".place("),
                () -> "layout bypasses component placement: " + path);
            assertFalse(source.contains("button.anchor("),
                () -> "layout duplicates a component hit plane: " + path);
        }
    }
}
