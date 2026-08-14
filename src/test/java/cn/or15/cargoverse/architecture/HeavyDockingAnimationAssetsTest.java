package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class HeavyDockingAnimationAssetsTest {
    @Test
    void staticHalvesStayLocalAndAnimatedRodIsExplicitlyBaked() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        Path models = root.resolve("src/main/resources/assets/cargoverse/models/block");
        assertBounds(models.resolve("heavy_docking.json"), 0.0D, 16.0D);
        assertBounds(models.resolve("heavy_docking_interface_part.json"), 0.0D, 16.0D);
        assertBounds(models.resolve("heavy_docking/connector_rod.json"), 16.0D, 26.0D);

        String client = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        assertTrue(client.contains("block/heavy_docking/connector_rod")
                && client.contains("event.register(HEAVY_DOCKING_CONNECTOR_ROD)"),
            "The BER partial must be registered for baking or it renders as a missing-model cube");

        String renderer = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/renderer/HeavyDockingInterfaceRenderer.java"));
        assertTrue(renderer.contains(
                "1.0F - blockEntity.renderedEngagementProgress(partialTick)"),
            "The authored rod coordinates must be the locked endpoint; only unlocking adds offset");
        assertTrue(renderer.contains("translate(-ROD_STROKE * unlockedOffset"),
            "The rod must retract along local negative X while unlocking");
    }

    private static void assertBounds(Path model, double expectedMinX, double expectedMaxX)
        throws Exception {
        JsonObject json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
        JsonArray elements = json.getAsJsonArray("elements");
        double minX = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        for (var element : elements) {
            JsonObject object = element.getAsJsonObject();
            minX = Math.min(minX, object.getAsJsonArray("from").get(0).getAsDouble());
            maxX = Math.max(maxX, object.getAsJsonArray("to").get(0).getAsDouble());
        }
        assertEquals(expectedMinX, minX);
        assertEquals(expectedMaxX, maxX);
    }
}
