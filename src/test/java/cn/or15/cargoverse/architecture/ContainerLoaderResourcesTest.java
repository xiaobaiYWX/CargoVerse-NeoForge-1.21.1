package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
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

class ContainerLoaderResourcesTest {
    private static final Path ASSETS = Path.of(
        "src/main/resources/assets/cargoverse");

    @Test
    void footprintContainsNineCellsForEveryHorizontalFacing() {
        assertEquals(9, ContainerLoaderBlock.Part.values().length);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(ContainerLoaderBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(9, positions.size());
            assertTrue(positions.contains(BlockPos.ZERO));
            assertFalse(positions.contains(BlockPos.ZERO.above()));
            assertFalse(positions.contains(BlockPos.ZERO
                .relative(facing.getClockWise().getOpposite()).above()));
            assertFalse(positions.contains(BlockPos.ZERO
                .relative(facing.getClockWise()).above()));
            assertTrue(positions.contains(BlockPos.ZERO
                .relative(facing.getOpposite()).above()));
        }
    }

    @Test
    void exportedModelAndTextureMatchAuthoredContainerLoader() throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve(
            "models/block/container_loader/complete.json"))).getAsJsonObject();
        assertEquals("cargoverse:block/container_loader",
            model.getAsJsonObject("textures").get("0").getAsString());
        JsonArray elements = model.getAsJsonArray("elements");
        assertEquals(21, elements.size());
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
        assertEquals(0.0D, minY);
        assertEquals(0.0D, minZ);
        assertEquals(32.0D, maxX);
        assertEquals(32.0D, maxY);
        assertEquals(32.0D, maxZ);
        assertTrue(model.has("display"));
        assertTrue(elements.asList().stream().map(value -> value.getAsJsonObject())
            .anyMatch(element -> element.getAsJsonArray("from").get(0).getAsDouble() == 6.0D
                && element.getAsJsonArray("from").get(1).getAsDouble() == 23.0D
                && element.getAsJsonArray("to").get(0).getAsDouble() == 26.0D));
        assertTrue(elements.asList().stream().map(value -> value.getAsJsonObject())
            .anyMatch(element -> element.getAsJsonArray("from").get(0).getAsDouble() == 6.0D
                && element.getAsJsonArray("from").get(1).getAsDouble() == 19.0D
                && element.getAsJsonArray("to").get(0).getAsDouble() == 30.0D));
        assertTrue(elements.asList().stream().map(value -> value.getAsJsonObject())
            .anyMatch(element -> element.getAsJsonArray("from").get(0).getAsDouble() == -6.0D
                && element.getAsJsonArray("from").get(1).getAsDouble() == 23.0D
                && element.getAsJsonArray("to").get(0).getAsDouble() == 5.0D));

        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/container_loader.png").toFile());
        assertNotNull(texture);
        assertEquals(128, texture.getWidth());
        assertEquals(128, texture.getHeight());
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "blockstates/container_loader.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/item/container_loader.json")));
    }

}
