package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoManufacturingPlatformResourcesTest {
    private static final Path ASSETS = Path.of(
        "src/main/resources/assets/cargoverse");
    private static final Path JAVA = Path.of(
        "src/main/java/cn/or15/cargoverse");

    @Test
    void footprintContainsFifteenUniqueCellsForEveryHorizontalFacing() {
        assertEquals(15, CargoManufacturingPlatformBlock.Part.values().length);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(CargoManufacturingPlatformBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(15, positions.size());
            assertTrue(positions.contains(BlockPos.ZERO));
            assertTrue(positions.contains(BlockPos.ZERO
                .relative(facing.getOpposite()).above(2)));
            assertTrue(positions.contains(BlockPos.ZERO.relative(facing)));
        }
    }

    @Test
    void bodyModelKeepsMeterBasesAndExcludesButtonPlaceholders()
        throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve(
            "models/block/cargo_manufacturing_platform/body.json")))
            .getAsJsonObject();
        assertEquals("cargoverse:block/cargo_manufacturing_platform",
            model.getAsJsonObject("textures").get("0").getAsString());
        JsonArray elements = model.getAsJsonArray("elements");
        assertEquals(27, elements.size());
        assertFalse(model.toString().contains("#missing"));
        assertTrue(model.toString().contains("splitflapdisplay_stock_costs"));
        assertFalse(model.toString().contains("max_durability"));
        assertFalse(model.toString().contains("WorldUiButtonComponents"));

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (var value : elements) {
            JsonObject element = value.getAsJsonObject();
            JsonArray from = element.getAsJsonArray("from");
            JsonArray to = element.getAsJsonArray("to");
            minX = Math.min(minX, from.get(0).getAsDouble());
            minY = Math.min(minY, from.get(1).getAsDouble());
            minZ = Math.min(minZ, from.get(2).getAsDouble());
            maxX = Math.max(maxX, to.get(0).getAsDouble());
            maxY = Math.max(maxY, to.get(1).getAsDouble());
            maxZ = Math.max(maxZ, to.get(2).getAsDouble());
        }
        assertEquals(-16.0D, minX);
        assertEquals(-16.0D, minY);
        assertEquals(-8.0D, minZ);
        assertEquals(32.0D, maxX);
        assertEquals(32.0D, maxY);
        assertEquals(32.0D, maxZ);
        assertTrue(minX >= -16.0D && minY >= -16.0D && minZ >= -16.0D);
        assertTrue(maxX <= 32.0D && maxY <= 32.0D && maxZ <= 32.0D);

        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/cargo_manufacturing_platform.png").toFile());
        assertNotNull(texture);
        assertEquals(256, texture.getWidth());
        assertEquals(256, texture.getHeight());
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "blockstates/cargo_manufacturing_platform.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/item/cargo_manufacturing_platform.json")));
    }

    @Test
    void adminPanelUsesControllerAuthorityAndSpawnConfiguration()
        throws Exception {
        String block = Files.readString(JAVA.resolve(
            "block/CargoManufacturingPlatformBlock.java"));
        String entity = Files.readString(JAVA.resolve(
            "blockentity/CargoManufacturingPlatformBlockEntity.java"));
        String screen = Files.readString(JAVA.resolve(
            "client/screen/CargoManufacturingPlatformAdminScreen.java"));
        String packet = Files.readString(JAVA.resolve(
            "network/UpdateCargoManufacturingPlatformConfigPacket.java"));
        String renderer = Files.readString(JAVA.resolve(
            "client/renderer/CargoManufacturingPlatformRenderer.java"));
        assertTrue(block.contains("CargoVerseAdminModeSavedData"));
        assertTrue(block.contains("controllerPosition(pos, state)"));
        assertTrue(block.contains("implements WorldUiPart"));
        assertTrue(block.contains("WorldUiInteractionService.GLOBAL.dispatch"));
        assertTrue(block.contains("resolveWorldUiController"));
        assertTrue(block.contains(
            "OpenCargoManufacturingPlatformAdminScreenPacket"));
        assertTrue(entity.contains("extends BlockEntity"));
        assertTrue(screen.contains(
            "UpdateCargoManufacturingPlatformConfigPacket"));
        assertTrue(packet.contains("CargoVerseAdminModeSavedData"));
        assertTrue(packet.contains("distanceToSqr"));
        assertTrue(packet.contains("setTerminalConfig"));
        assertTrue(renderer.contains(
            "cargo_manufacturing_platform/body"));
        assertTrue(renderer.contains("poseStack.translate(0.0D, 1.0D, 0.0D)"));
        assertTrue(renderer.contains("WorldUiWorldRenderer"));
        assertTrue(renderer.contains("WorldUiButtonComponentRenderer"));
        assertTrue(renderer.contains("HolographicProjection"));
    }

    @Test
    void displayDeclaresTheAnnotatedInstrumentPurposes() throws Exception {
        String display = Files.readString(JAVA.resolve(
            "client/gui/terminal/CargoManufacturingPlatformDisplay.java"));
        for (String purpose : java.util.List.of(
            "manufacturing_container_name", "cargo_class",
            "satisfied_transport_requirements", "occupied_dispatch_points",
            "stock_material", "stock_material_icon", "stock_availability",
            "maximum_payload", "empty_container_mass",
            "manufacturing_price")) {
            assertTrue(display.contains("\"" + purpose + "\""),
                () -> "Missing manufacturing instrument purpose: "
                + purpose);
        }
        assertTrue(display.contains("InstrumentInfo.localized(purpose)"));
    }
}
