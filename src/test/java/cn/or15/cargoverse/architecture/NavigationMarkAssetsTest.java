package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class NavigationMarkAssetsTest {
    @Test
    void authoredModelIsSplitWithoutOverlapAndNormalizedToTheMainBlock() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        Path models = root.resolve("src/main/resources/assets/cargoverse/models/block/navigation_mark");
        assertModel(models.resolve("base.json"), 2, -16.0D, 25.0D);
        assertModel(models.resolve("rotor.json"), 9, 18.0D, 32.0D);
        assertModel(models.resolve("complete.json"), 11, -16.0D, 32.0D);
        assertTrue(Files.isRegularFile(root.resolve(
            "src/main/resources/assets/cargoverse/textures/block/navigation_mark.png")));
    }

    @Test
    void rotorUsesItsAuthoredPivotAndClockwiseWorldTimeAnimation() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String renderer = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/renderer/NavigationMarkRenderer.java"));
        assertTrue(renderer.contains("ROTOR_PIVOT_Y = 29.0D / 16.0D"));
        assertTrue(renderer.contains("poseStack.translate(0.0D, 1.0D, 0.0D)"));
        assertTrue(renderer.contains("Axis.YN.rotationDegrees(gameTime * ROTATION_DEGREES_PER_TICK)"));

        String client = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        assertTrue(client.contains("event.register(NAVIGATION_MARK_BASE)"));
        assertTrue(client.contains("event.register(NAVIGATION_MARK_ROTOR)"));
    }

    @Test
    void navigationMarkerArtworkMatchesTheAuthoredSymmetricAssembly() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        Path artwork = root.resolve(
            "src/main/resources/assets/cargoverse/textures/gui/trade_map/navigation_marker_background");
        assertImageSize(artwork.resolve("start.png"), 17, 73);
        assertImageSize(artwork.resolve("extension.png"), 36, 40);
        assertImageSize(artwork.resolve("end.png"), 16, 40);
        assertImageSize(artwork.resolve("end1.png"), 16, 40);

        String overlay = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/trademap/TradeMapTableOverlayRenderer.java"));
        assertTrue(overlay.contains("visible.navigation()"),
            "In-world chart tables must use the same navigation marker layer");
    }

    @Test
    void navigationSettingsRemainServerAuthorized() throws Exception {
        String packet = Files.readString(CargoVerseTestKit.projectRoot().resolve(
            "src/main/java/cn/or15/cargoverse/network/UpdateNavigationMarkSettingsPacket.java"));
        assertTrue(packet.contains("beacon.mayEdit(player.getUUID())"),
            "Navigation setting updates must verify the persisted owner on the server");
        assertTrue(packet.contains("player.hasPermissions(2)"),
            "Navigation setting updates must retain the explicit administrator override");
    }

    @Test
    void onlyTheMainNavigationMarkPartHasAnItemDrop() throws Exception {
        Path loot = CargoVerseTestKit.projectRoot().resolve(
            "src/main/resources/data/cargoverse/loot_table/blocks/navigation_mark.json");
        JsonObject root = JsonParser.parseString(Files.readString(loot)).getAsJsonObject();
        JsonArray conditions = root.getAsJsonArray("pools").get(0).getAsJsonObject()
            .getAsJsonArray("conditions");
        boolean mainOnly = false;
        for (var element : conditions) {
            JsonObject condition = element.getAsJsonObject();
            if ("minecraft:block_state_property".equals(
                condition.get("condition").getAsString())) {
                mainOnly = "cargoverse:navigation_mark".equals(
                    condition.get("block").getAsString())
                    && "main".equals(condition.getAsJsonObject("properties")
                        .get("part").getAsString());
            }
        }
        assertTrue(mainOnly, "Secondary navigation-mark parts must not drop items");
    }

    @Test
    void namingScreenAppliesBackgroundBlurBeforeRenderingItsUi() throws Exception {
        Path root = CargoVerseTestKit.projectRoot();
        String screen = Files.readString(root.resolve(
            "src/main/java/cn/or15/cargoverse/client/screen/NavigationMarkScreen.java"));
        int backgroundPass = screen.indexOf(
            "super.render(graphics, mouseX, mouseY, partialTick)");
        int panelPass = screen.indexOf("UiSkin.drawCargoVersePanel");
        int inputPass = screen.indexOf(
            "this.nameBox.render(graphics, mouseX, mouseY, partialTick)");

        assertTrue(screen.contains("addWidget(this.nameBox)"),
            "The edit box must remain interactive without being rendered by Screen");
        assertTrue(backgroundPass >= 0 && backgroundPass < panelPass,
            "The blurred background must be rendered before the panel");
        assertTrue(panelPass < inputPass,
            "The edit box must be rendered explicitly after the panel");
    }

    private static void assertModel(Path path, int expectedElements,
                                    double expectedMinY, double expectedMaxY) throws Exception {
        JsonObject json = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        assertEquals("cargoverse:block/navigation_mark",
            json.getAsJsonObject("textures").get("0").getAsString());
        JsonArray elements = json.getAsJsonArray("elements");
        assertEquals(expectedElements, elements.size());
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (var element : elements) {
            JsonObject object = element.getAsJsonObject();
            minY = Math.min(minY, object.getAsJsonArray("from").get(1).getAsDouble());
            maxY = Math.max(maxY, object.getAsJsonArray("to").get(1).getAsDouble());
        }
        assertEquals(expectedMinY, minY);
        assertEquals(expectedMaxY, maxY);
    }

    private static void assertImageSize(Path path, int width, int height)
        throws Exception {
        var image = ImageIO.read(path.toFile());
        assertEquals(width, image.getWidth());
        assertEquals(height, image.getHeight());
    }
}
