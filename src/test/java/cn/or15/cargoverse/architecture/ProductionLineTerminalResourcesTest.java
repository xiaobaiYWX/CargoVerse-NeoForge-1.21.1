package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.ProductionLineTerminalBlock;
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

class ProductionLineTerminalResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/cargoverse");

    @Test
    void footprintContainsNineUniqueCellsForEveryHorizontalFacing() {
        assertEquals(9, ProductionLineTerminalBlock.Part.values().length);
        for (Direction facing : new Direction[]{
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(ProductionLineTerminalBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(9, positions.size());
            assertTrue(positions.contains(BlockPos.ZERO));
            assertFalse(positions.contains(BlockPos.ZERO.above().relative(facing)));
        }
    }

    @Test
    void exportedModelUsesValidGameTexturesAndRotationAngles() throws Exception {
        Path modelPath = ASSETS.resolve("models/block/production_line_terminal/complete.json");
        JsonObject model = JsonParser.parseString(Files.readString(modelPath)).getAsJsonObject();
        assertEquals("cargoverse:block/production_line_terminal",
            model.getAsJsonObject("textures").get("0").getAsString());
        Set<Double> validAngles = Set.of(-45.0D, -22.5D, 0.0D, 22.5D, 45.0D);
        JsonArray elements = model.getAsJsonArray("elements");
        assertFalse(elements.isEmpty());
        for (var elementValue : elements) {
            JsonObject element = elementValue.getAsJsonObject();
            if (element.has("rotation")) {
                assertTrue(validAngles.contains(
                    element.getAsJsonObject("rotation").get("angle").getAsDouble()));
            }
        }

        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/production_line_terminal.png").toFile());
        assertNotNull(texture);
        assertEquals(128, texture.getWidth());
        assertEquals(128, texture.getHeight());
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "blockstates/production_line_terminal.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/item/production_line_terminal.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/block/production_line_terminal/body.json")));
        Path components = ASSETS.resolve(
            "models/block/world_ui/button/production_line_terminal");
        assertTrue(Files.isRegularFile(components.resolve(
            "preview_previous.json")));
        assertTrue(Files.isRegularFile(components.resolve("preview_next.json")));
        assertTrue(Files.isRegularFile(components.resolve("slot_previous.json")));
        assertTrue(Files.isRegularFile(components.resolve("slot_next.json")));
        assertTrue(Files.isRegularFile(components.resolve("confirm.json")));
    }
}
