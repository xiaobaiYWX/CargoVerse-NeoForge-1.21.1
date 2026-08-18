package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingAnimationArchitectureTest {
    @Test
    void connectorUsesRuntimePartsInsteadOfUnsupportedElementRotations() throws Exception {
        Path project = CargoVerseTestKit.projectRoot();
        Path models = project.resolve(
            "src/main/resources/assets/cargoverse/models/block/cargo_docking_connector");
        JsonObject base = model(models.resolve("base.json"));
        JsonObject lock = model(models.resolve("connector_lock.json"));
        JsonObject item = model(project.resolve(
            "src/main/resources/assets/cargoverse/models/item/cargo_docking_connector.json"));

        assertEquals(22, base.getAsJsonArray("elements").size());
        assertEquals(2, lock.getAsJsonArray("elements").size());
        assertEquals("cargoverse:block/cargo_docking_connector/cargo_docking_connector",
            lock.getAsJsonObject("textures").get("0").getAsString());
        JsonObject display = item.getAsJsonObject("display");
        assertEquals(0.4D, display.getAsJsonObject("firstperson_righthand")
            .getAsJsonArray("scale").get(0).getAsDouble());
        assertEquals(0.375D, display.getAsJsonObject("thirdperson_righthand")
            .getAsJsonArray("scale").get(0).getAsDouble());
        assertEquals(225.0D, display.getAsJsonObject("gui")
            .getAsJsonArray("rotation").get(1).getAsDouble());
        assertEquals(0.625D, display.getAsJsonObject("gui")
            .getAsJsonArray("scale").get(0).getAsDouble());
        assertEquals(3.0D, display.getAsJsonObject("ground")
            .getAsJsonArray("translation").get(1).getAsDouble());
        for (int index = 0; index < 4; index++) {
            JsonObject handle = model(models.resolve("handle_" + index + ".json"));
            assertEquals(1, handle.getAsJsonArray("elements").size());
            assertTrue(!handle.getAsJsonArray("elements").get(0).getAsJsonObject().has("rotation"),
                "Handle partials must be exported at zero rotation; the renderer owns the keyframe angle");
        }

        String renderer = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/client/renderer/CargoDockingConnectorRenderer.java"));
        assertTrue(renderer.contains("cargo_docking_connector/connector_lock"));
        assertTrue(renderer.contains("cargo_docking_connector/handle_0"));
        assertTrue(renderer.contains("connector.renderedLockOffset(partialTick)"));
        assertTrue(renderer.contains("connector.renderedHandleAngle(partialTick)"));
        assertTrue(renderer.contains("Axis.XP.rotationDegrees(angle)"));
        assertTrue(renderer.contains("Axis.ZP.rotationDegrees(angle)"));
        assertTrue(renderer.contains("DISPLAY_ITEM_SCALE = 0.35F"));
        assertTrue(renderer.contains("renderHoveredSlot(connector, poseStack, buffer)"));
        assertTrue(renderer.contains("LevelRenderer.renderLineBox"));
        String client = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        assertTrue(client.contains("event.register(CARGO_DOCKING_CONNECTOR_LOCK)"),
            "Dynamic lock model must be registered before the model-baking stage");
        assertTrue(client.contains("event.register(handle)"),
            "Every dynamic handle model must be registered before the model-baking stage");
        String block = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/block/CargoDockingConnectorBlock.java"));
        assertTrue(block.contains("CargoDockingPortBlockEntity.clientTick("),
            "The ordinary connector must tick its visual interpolator on the client");
    }

    private static JsonObject model(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

}
