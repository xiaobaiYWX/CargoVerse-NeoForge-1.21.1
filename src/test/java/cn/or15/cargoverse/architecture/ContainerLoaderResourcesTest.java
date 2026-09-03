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
    private static final Path JAVA = Path.of(
        "src/main/java/cn/or15/cargoverse");

    @Test
    void footprintContainsNineStructuralCellsForEveryHorizontalFacing() {
        // The tenth enum value is retained only to remove old saved placeholders.
        assertEquals(10, ContainerLoaderBlock.Part.values().length);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(ContainerLoaderBlock.Part.values())
                .filter(ContainerLoaderBlock.Part::structural)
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

    @Test
    void adminBindingAndWorldUiUseTheControllerAuthority() throws Exception {
        String block = Files.readString(JAVA.resolve(
            "block/ContainerLoaderBlock.java"));
        String entity = Files.readString(JAVA.resolve(
            "blockentity/ContainerLoaderBlockEntity.java"));
        String loadingService = Files.readString(JAVA.resolve(
            "trade/CargoLoadingService.java"));
        String renderer = Files.readString(JAVA.resolve(
            "client/renderer/ContainerLoaderRenderer.java"));
        String screen = Files.readString(JAVA.resolve(
            "client/screen/ContainerLoaderAdminScreen.java"));
        String packet = Files.readString(JAVA.resolve(
            "network/UpdateContainerLoaderTradePointPacket.java"));
        String physicalRefresh = Files.readString(JAVA.resolve(
            "cargo/CargoPhysicalRefreshService.java"));
        String massRefresh = Files.readString(JAVA.resolve(
            "cargo/CargoPhysicalMassService.java"));
        String sableAdapter = Files.readString(JAVA.resolve(
            "physics/SableCargoPhysicsAdapter.java"));
        assertTrue(block.contains("CargoVerseAdminModeSavedData"));
        assertTrue(block.contains("OpenContainerLoaderAdminScreenPacket"));
        assertTrue(block.contains("implements WorldUiPart"));
        assertTrue(block.contains("ContainerLoaderBlockEntity::serverTick"));
        assertTrue(entity.contains("TradePointInstanceBindingTarget"));
        assertTrue(entity.contains("bindTradePointInstance"));
        assertTrue(entity.contains("TradePointId"));
        assertTrue(entity.contains("implements WorldUiController"));
        assertTrue(entity.contains("ContainerLoaderDisplaySnapshot"));
        assertTrue(renderer.contains("container_loader/complete"));
        assertTrue(renderer.contains("WorldUiWorldRenderer.render"));
        assertTrue(renderer.contains("WorldUiButtonComponentRenderer.render"));
        assertTrue(renderer.contains("WorldUiLargeButtonComponentRenderer.render"));
        assertTrue(renderer.contains("WorldUiSliderComponentRenderer.render"));
        assertTrue(entity.contains("changeSelectedContainer"));
        assertTrue(entity.contains("changeSelectedCargo"));
        assertTrue(entity.contains("setRequestedUnits"));
        assertTrue(entity.contains("CargoLoadingService.tryLoadAtTradePoint"));
        assertFalse(loadingService.contains("tryLoadDirect"));
        assertTrue(loadingService.contains(
            "OptionEvaluation option = evaluateOption"));
        assertTrue(loadingService.contains(
            "TradePointInventoryService.consumeOutputUnits"));
        assertTrue(loadingService.contains("try (CargoTradeTransaction transaction"));
        assertTrue(loadingService.contains("CargoTradeSerialExecutor.execute"));
        assertTrue(loadingService.contains("repository.save(updated)"));
        assertTrue(loadingService.contains("payment.receipt()::refund"));
        assertTrue(loadingService.contains("pointData.put(previousPoint)"));
        assertTrue(loadingService.contains(
            "CargoPhysicalRefreshService.scheduleAfterTransaction"));
        assertTrue(physicalRefresh.contains("CargoPhysicalMassService.refresh"));
        assertTrue(physicalRefresh.contains("CargoPhysicalAppearanceService.refresh"));
        assertTrue(massRefresh.contains("asset.container().emptyMass()"));
        assertTrue(massRefresh.contains("asset.load().cargoMass()"));
        assertTrue(physicalRefresh.contains("TRANSACTION_DEBOUNCE_TICKS = 20L"));
        assertTrue(sableAdapter.contains("subLevel.buildMassTracker()"));
        assertTrue(sableAdapter.contains("onStatsChanged(subLevel)"));
        assertTrue(sableAdapter.contains("wakeUp(subLevel)"));
        assertTrue(screen.contains("void removed()"));
        assertTrue(screen.contains("UpdateContainerLoaderTradePointPacket"));
        assertTrue(packet.contains("CargoVerseAdminModeSavedData"));
        assertTrue(packet.contains("distanceToSqr"));
    }

    @Test
    void legacyCargoLoadingTerminalIsCompletelyRemoved() throws Exception {
        for (String path : Set.of(
            "block/CargoLoadingTerminalBlock.java",
            "blockentity/CargoLoadingTerminalBlockEntity.java",
            "menu/CargoLoadingTerminalMenu.java",
            "client/screen/CargoLoadingTerminalScreen.java",
            "network/TriggerCargoLoadingPacket.java")) {
            assertFalse(Files.exists(JAVA.resolve(path)), path);
        }
        for (String path : Set.of(
            "blockstates/cargo_loading_terminal.json",
            "models/block/cargo_loading_terminal.json",
            "models/item/cargo_loading_terminal.json")) {
            assertFalse(Files.exists(ASSETS.resolve(path)), path);
        }
        String service = Files.readString(JAVA.resolve(
            "trade/CargoLoadingService.java"));
        assertFalse(service.contains("CargoLoadingTerminal"));
        assertFalse(Files.readString(ASSETS.resolve("lang/zh_cn.json"))
            .contains("cargo_loading_terminal"));
        assertFalse(Files.readString(ASSETS.resolve("lang/en_us.json"))
            .contains("cargo_loading_terminal"));
    }
}
