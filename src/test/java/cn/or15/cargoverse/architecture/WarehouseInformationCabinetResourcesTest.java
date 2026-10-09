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
    private static final Path JAVA = Path.of(
        "src/main/java/cn/or15/cargoverse");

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
        assertEquals(4, elements.size());
        long buttonCount = elements.asList().stream()
            .map(value -> value.getAsJsonObject())
            .filter(element -> element.has("name")
                && "button".equals(element.get("name").getAsString()))
            .count();
        assertEquals(2, buttonCount);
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
        assertEquals(5.0D, minZ);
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

    @Test
    void cabinetUsesSharedInstrumentsWorldUiAndEditableAdminBinding()
        throws Exception {
        String blockEntity = Files.readString(JAVA.resolve(
            "blockentity/WarehouseInformationCabinetBlockEntity.java"));
        String renderer = Files.readString(JAVA.resolve(
            "client/renderer/WarehouseInformationCabinetRenderer.java"));
        String client = Files.readString(JAVA.resolve(
            "client/CargoVerseClient.java"));
        String display = Files.readString(JAVA.resolve(
            "client/gui/terminal/WarehouseInformationCabinetDisplay.java"));
        String screen = Files.readString(JAVA.resolve(
            "client/screen/WarehouseInformationCabinetAdminScreen.java"));
        String updatePacket = Files.readString(JAVA.resolve(
            "network/UpdateWarehouseInformationCabinetTradePointPacket.java"));
        String block = Files.readString(JAVA.resolve(
            "block/WarehouseInformationCabinetBlock.java"));
        String worldUi = Files.readString(JAVA.resolve(
            "worldui/terminal/WarehouseInformationCabinetWorldUi.java"));
        String blocks = Files.readString(JAVA.resolve("registry/ModBlocks.java"));
        assertTrue(blockEntity.contains("implements WorldUiController"));
        assertTrue(blockEntity.contains("TradePointSnapshotFactory.create("));
        assertTrue(blockEntity.contains("snapshot.acquisitionGoods()"));
        assertTrue(blockEntity.contains("snapshot.outputCargoUnitsEntries()"));
        assertTrue(renderer.contains("WorldUiWorldRenderer.render("));
        assertTrue(renderer.contains("DISPLAY.render(context, state)"));
        assertTrue(renderer.contains("WorldUiButtonComponentRenderer.renderPlaced("));
        assertTrue(renderer.contains("WarehouseInformationCabinetWorldUi.PHYSICAL_BUTTONS"));
        assertFalse(renderer.contains("WorldUiButtonModelAnimation.translate("));
        assertFalse(renderer.contains("PartialModel[] BUTTON_MODELS"));
        assertFalse(client.contains("WAREHOUSE_INFORMATION_CABINET_BUTTONS"));
        assertTrue(display.contains("new SplitFlapDisplay("));
        assertTrue(display.contains("new IconMonitor("));
        assertTrue(display.contains("new CompactPercentageBar("));
        assertTrue(screen.contains("void removed()"));
        assertTrue(screen.contains("UpdateWarehouseInformationCabinetTradePointPacket"));
        assertTrue(updatePacket.contains("CargoVerseAdminModeSavedData"));
        assertTrue(updatePacket.contains("distanceToSqr"));
        assertTrue(block.contains("implements WorldUiPart"));
        assertTrue(block.contains("WorldUiInteractionService.GLOBAL.dispatch("));
        assertFalse(worldUi.contains("SELECT_INPUT_ACTION"));
        assertFalse(worldUi.contains("SELECT_OUTPUT_ACTION"));
        assertTrue(worldUi.contains("PAGE_PREVIOUS_ACTION"));
        assertTrue(worldUi.contains("PAGE_NEXT_ACTION"));
        assertTrue(blocks.contains("warehouse_input_information_cabinet"));
        assertTrue(blocks.contains("warehouse_output_information_cabinet"));
        assertTrue(blockEntity.contains("cabinet.inventorySide()"));
        assertFalse(blockEntity.contains("InputSelected"));
        assertTrue(worldUi.contains("WorldUiButtonSet.builder("));
        assertTrue(worldUi.contains("WorldUiButtonInstance"));
        assertFalse(worldUi.contains(".button("));
    }

    @Test
    void inventoryCanvasLeavesPageInstrumentsOnTheSideOverlay()
        throws Exception {
        String display = Files.readString(JAVA.resolve(
            "client/gui/terminal/WarehouseInformationCabinetDisplay.java"));
        assertTrue(display.contains("state.selectedModeLabel() + \"目录\""));
        assertTrue(display.contains("state.selectedEntryCount()"));
        assertTrue(display.contains("new SurfaceRect(x + 29, y, 219, 22)"));
        assertTrue(display.contains("new SurfaceRect(x + 29, y + 24, 96, 27)"));
        assertTrue(display.contains("new SurfaceRect(x + 133, y + 24, 115, 27)"));
        assertTrue(display.contains("new SurfaceRect(8, 156, 112, 32)"));
        assertTrue(display.contains("CAPACITY.renderAnimated"));
        assertFalse(display.contains("\" ×\" + compactAmount(entry.supply())"));
        assertFalse(display.contains("Component.literal(\"INPUT\")"));
        assertFalse(display.contains("Component.literal(\"OUTPUT\")"));
        assertFalse(display.contains("TITLE.renderAnimated"));
        assertTrue(display.contains("\"page_status\".equals(context.surfaceId())"));
        assertTrue(display.contains("PAGE.renderAnimated"));
    }
}
