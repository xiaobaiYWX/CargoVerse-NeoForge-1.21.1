package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.TradePointInformationCabinetBlock;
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

class TradePointInformationCabinetResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/cargoverse");

    @Test
    void footprintContainsSixUniqueCellsForEveryHorizontalFacing() {
        assertEquals(6, TradePointInformationCabinetBlock.Part.values().length);
        for (Direction facing : new Direction[]{
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(TradePointInformationCabinetBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(6, positions.size());
            assertTrue(positions.contains(BlockPos.ZERO));
            assertTrue(positions.contains(BlockPos.ZERO.above()));
        }
    }

    @Test
    void exportedModelAndTextureMatchThreeByTwoHalfBlockCabinet()
        throws Exception {
        Path modelPath = ASSETS.resolve(
            "models/block/trade_point_information_cabinet/complete.json");
        JsonObject model = JsonParser.parseString(Files.readString(modelPath))
            .getAsJsonObject();
        assertEquals("cargoverse:block/trade_point_information_cabinet",
            model.getAsJsonObject("textures").get("0").getAsString());

        JsonArray elements = model.getAsJsonArray("elements");
        assertFalse(elements.isEmpty());
        assertEquals(6, elements.size());
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        for (var elementValue : elements) {
            JsonObject element = elementValue.getAsJsonObject();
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
        assertEquals(8.0D, minZ);
        assertEquals(32.0D, maxX);
        assertEquals(32.0D, maxY);
        assertEquals(16.0D, maxZ);
        assertTrue(model.has("display"));
        JsonObject guiDisplay = model.getAsJsonObject("display")
            .getAsJsonObject("gui");
        assertEquals(0.25D, guiDisplay.getAsJsonArray("scale")
            .get(0).getAsDouble());
        assertTrue(elements.asList().stream().map(value -> value.getAsJsonObject())
            .anyMatch(element -> element.getAsJsonArray("from").get(0).getAsDouble() == -15.0D
                && element.getAsJsonArray("from").get(1).getAsDouble() == 24.0D
                && element.getAsJsonArray("from").get(2).getAsDouble() == 12.0D
                && element.getAsJsonArray("to").get(0).getAsDouble() == 15.0D
                && element.getAsJsonArray("to").get(1).getAsDouble() == 32.0D
                && element.getAsJsonArray("to").get(2).getAsDouble() == 14.0D));

        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/trade_point_information_cabinet.png").toFile());
        assertNotNull(texture);
        assertEquals(128, texture.getWidth());
        assertEquals(128, texture.getHeight());
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "blockstates/trade_point_information_cabinet.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/item/trade_point_information_cabinet.json")));
    }

    @Test
    void cabinetUsesSharedWorldUiPipelineAndExistingTradePointAssets()
        throws Exception {
        Path javaRoot = Path.of("src/main/java/cn/or15/cargoverse");
        String blockEntity = Files.readString(javaRoot.resolve(
            "blockentity/TradePointInformationCabinetBlockEntity.java"));
        String renderer = Files.readString(javaRoot.resolve(
            "client/renderer/TradePointInformationCabinetRenderer.java"));
        String display = Files.readString(javaRoot.resolve(
            "client/gui/terminal/TradePointInformationCabinetDisplay.java"));
        String definition = Files.readString(javaRoot.resolve(
            "worldui/terminal/TradePointInformationCabinetWorldUi.java"));
        assertTrue(blockEntity.contains("implements TradePointRegistrationAnchor, WorldUiController"));
        assertTrue(blockEntity.contains("TradePointSnapshotFactory.create("));
        assertTrue(blockEntity.contains("snapshot.displayName()"));
        assertTrue(blockEntity.contains("UiTradePointDisplayName"));
        assertTrue(blockEntity.contains("UiActivityDelta"));
        assertTrue(renderer.contains("WorldUiWorldRenderer.render("));
        assertTrue(renderer.contains("DISPLAY.render(context, state)"));
        assertTrue(display.contains("textures/gui/elements/"));
        assertTrue(display.contains("textures/gui/prosperity/level_"));
        assertTrue(display.contains("new SplitFlapDisplay("));
        assertTrue(display.contains("new DeltaIndicator("));
        assertTrue(display.contains("new IconMonitor("));
        assertTrue(display.contains("new StatusLight("));
        assertTrue(display.contains("renderTradePointName(context, state.displayName())"));
        assertFalse(display.contains("renderProsperityOverview("));
        assertTrue(definition.contains("WorldUiSurfaceDefinition.overlay(\"prosperity\""));
        assertTrue(definition.contains("WorldUiSurfaceDefinition.overlay(\"metrics\""));
    }

    @Test
    void cabinetOwnsDefinitionBindingWhileOtherTerminalsOnlyReceiveUuid()
        throws Exception {
        Path javaRoot = Path.of("src/main/java/cn/or15/cargoverse");
        String blockEntity = Files.readString(javaRoot.resolve(
            "blockentity/TradePointInformationCabinetBlockEntity.java"));
        String screen = Files.readString(javaRoot.resolve(
            "client/screen/TradePointInformationCabinetAdminScreen.java"));
        String updatePacket = Files.readString(javaRoot.resolve(
            "network/UpdateTradePointInformationCabinetDefinitionPacket.java"));
        String structureBridge = Files.readString(javaRoot.resolve(
            "trade/TradePointStructureGenerationBridge.java"));
        String itemVendingMachine = Files.readString(javaRoot.resolve(
            "blockentity/ItemVendingMachineBlockEntity.java"));
        String definitionResolver = Files.readString(javaRoot.resolve(
            "trade/TradePointDefinitionResolver.java"));
        String bindingTarget = Files.readString(javaRoot.resolve(
            "trade/TradePointInstanceBindingTarget.java"));

        assertTrue(blockEntity.contains("setTradePointDefinitionId("));
        assertTrue(blockEntity.contains("TradePointDefinitionReloadListener"));
        assertTrue(screen.contains("trade_point_definition_id"));
        assertTrue(screen.contains("UpdateTradePointInformationCabinetDefinitionPacket"));
        assertTrue(updatePacket.contains("CargoVerseAdminModeSavedData"));
        assertTrue(updatePacket.contains("distanceToSqr"));
        assertTrue(updatePacket.contains("setTradePointDefinitionId("));
        assertTrue(structureBridge.contains(
            "instanceof TradePointInstanceBindingTarget target"));
        assertTrue(structureBridge.contains(
            "target.bindTradePointInstance(instanceId)"));
        assertTrue(bindingTarget.contains(
            "void bindTradePointInstance(String tradePointId)"));
        assertTrue(itemVendingMachine.contains(
            "implements TradePointInstanceBindingTarget, WorldUiController"));
        assertTrue(itemVendingMachine.contains(
            "bindTradePointInstance(String id)"));
        assertFalse(itemVendingMachine.contains(
            "bindTradePointInstance(String tradePointId, String tradePointDefinitionId)"));
        assertFalse(definitionResolver.contains(
            "registered.isBlank() ? tradePointId : registered"));
        assertTrue(definitionResolver.contains("resolveBound("));
        assertFalse(definitionResolver.contains("TradePointIds.DEFAULT"));
    }
}
