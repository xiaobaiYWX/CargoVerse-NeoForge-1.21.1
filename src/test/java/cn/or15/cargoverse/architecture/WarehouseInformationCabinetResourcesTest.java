package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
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

class WarehouseInformationCabinetResourcesTest {
    private static final Path ASSETS = Path.of(
        "src/main/resources/assets/cargoverse");

    @Test
    void footprintContainsSixUniqueCellsForEveryHorizontalFacing() {
        assertEquals(6, WarehouseInformationCabinetBlock.Part.values().length);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(WarehouseInformationCabinetBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(6, positions.size());
            assertTrue(positions.contains(BlockPos.ZERO));
            assertTrue(positions.contains(BlockPos.ZERO.above()));
        }
    }

    @Test
    void exportedModelAndTextureMatchThreeByTwoCabinet() throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(ASSETS.resolve(
            "models/block/warehouse_information_cabinet/complete.json")))
            .getAsJsonObject();
        assertEquals("cargoverse:block/warehouse_information_cabinet",
            model.getAsJsonObject("textures").get("0").getAsString());
        JsonArray elements = model.getAsJsonArray("elements");
        assertFalse(elements.isEmpty());
        assertEquals(24, elements.size());
        long buttonCount = elements.asList().stream()
            .map(value -> value.getAsJsonObject())
            .filter(element -> element.has("name")
                && "WorldUiButtonComponents.NORMAL".equals(
                    element.get("name").getAsString()))
            .count();
        assertEquals(0, buttonCount);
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
        assertEquals(5.5D, minZ);
        assertEquals(32.0D, maxX);
        assertEquals(32.0D, maxY);
        assertEquals(16.0D, maxZ);
        assertTrue(model.has("display"));

        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/warehouse_information_cabinet.png").toFile());
        assertNotNull(texture);
        assertEquals(128, texture.getWidth());
        assertEquals(128, texture.getHeight());
        for (String side : java.util.List.of("input", "output")) {
            assertTrue(Files.isRegularFile(ASSETS.resolve(
                "blockstates/warehouse_" + side
                    + "_information_cabinet.json")));
            assertTrue(Files.isRegularFile(ASSETS.resolve(
                "models/item/warehouse_" + side
                    + "_information_cabinet.json")));
        }
        assertFalse(Files.exists(ASSETS.resolve(
            "blockstates/warehouse_information_cabinet.json")));
        assertFalse(Files.exists(ASSETS.resolve(
            "models/item/warehouse_information_cabinet.json")));
        Path modelRoot = ASSETS.resolve(
            "models/block/warehouse_information_cabinet");
        assertTrue(Files.isRegularFile(modelRoot.resolve("body.json")));
        Path components = ASSETS.resolve(
            "models/block/world_ui/button/warehouse_information_cabinet");
        assertFalse(Files.exists(components.resolve("select_input.json")));
        assertFalse(Files.exists(components.resolve("select_output.json")));
        assertTrue(Files.isRegularFile(components.resolve("page_previous.json")));
        assertTrue(Files.isRegularFile(components.resolve("page_next.json")));
    }

}
