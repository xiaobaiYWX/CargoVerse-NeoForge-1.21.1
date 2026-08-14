package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingPortAnimationArchitectureTest {
    @Test
    void passivePortKeepsStaticBaseAndFourRuntimeRotatedGrapples() throws Exception {
        Path project = CargoVerseTestKit.projectRoot();
        Path blockModels = project.resolve("src/main/resources/assets/cargoverse/models/block");
        JsonObject base = model(blockModels.resolve("cargo_docking_port/base.json"));

        assertEquals(5, base.getAsJsonArray("elements").size());
        for (int index = 0; index < 4; index++) {
            JsonObject grapple = model(blockModels.resolve("cargo_docking_port/grapple_" + index + ".json"));
            assertEquals(2, grapple.getAsJsonArray("elements").size());
            grapple.getAsJsonArray("elements").forEach(element -> assertEquals(0.0D,
                element.getAsJsonObject().getAsJsonObject("rotation").get("angle").getAsDouble()));
        }
        String renderer = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/client/renderer/CargoDockingConnectorRenderer.java"));
        assertTrue(renderer.contains("cargo_docking_port/grapple_0"));
        assertTrue(renderer.contains("renderedPortGrappleAngle(partialTick)"));
        String client = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/client/CargoVerseClient.java"));
        assertTrue(client.contains("event.register(grapple)"));
        String block = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/block/CargoDockingPortBlock.java"));
        assertFalse(block.contains("VISUAL_STATE"),
            "Passive animation must not mutate a Sable structure through BlockState changes");
        assertTrue(block.contains("CargoDockingPortBlockEntity.clientTick("));
        String blockEntity = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/CargoDockingPortBlockEntity.java"));
        assertTrue(blockEntity.contains("private final CargoDockingPortVisualController portVisual"));
        assertTrue(blockEntity.contains("this.portVisual.write(tag)"));
        assertTrue(blockEntity.contains("this.portVisual.read(tag)"));
        String visualSetter = blockEntity.substring(blockEntity.indexOf("void setPortVisualState("),
            blockEntity.indexOf("public Vec3 getDockingSurfacePosition()"));
        assertFalse(visualSetter.contains("setBlock("),
            "Visual synchronization after constraint creation must not rebuild the moving structure");
        String visualController = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/CargoDockingPortVisualController.java"));
        assertTrue(visualController.contains("tag.putString(TAG"));
        assertTrue(visualController.contains("ClientboundBlockEntityDataPacket packet"));
        assertTrue(visualController.contains("player.connection.send(packet)"));
        assertFalse(visualController.contains("notifyUpdate("),
            "Passive animation packets must not mark the Sable structure's chunk as block-changed");
        assertFalse(visualController.contains("setBlock("));
        String groups = Files.readString(project.resolve(
            "src/main/java/cn/or15/cargoverse/blockentity/CargoDockingConnectorGroupManager.java"));
        assertTrue(groups.contains("for (BlockPos passive : nextAllPassives)"));
        assertTrue(groups.contains("setPassiveVisualState(level, passive, CargoDockingPortVisualState.NORMAL)"),
            "Every validated visual support port must close even though only the main port owns a constraint");
        assertTrue(groups.contains("runtime.supportSnapshot.allPassivePorts()"));
        assertTrue(groups.contains("CargoDockingPortVisualState.READY"),
            "All main and visual support ports must reopen when group ownership is cleared");
    }

    private static JsonObject model(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
