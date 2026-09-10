package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.test.CargoVerseTestKit;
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

class CargoUnloaderResourcesTest {
    private static final Path ROOT = CargoVerseTestKit.projectRoot();
    private static final Path ASSETS = ROOT.resolve(
        "src/main/resources/assets/cargoverse");
    private static final Path JAVA = ROOT.resolve(
        "src/main/java/cn/or15/cargoverse");

    @Test
    void authoredFootprintContainsOnlyTenOccupiedCells() {
        assertEquals(10, CargoUnloaderBlock.Part.values().length);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            Arrays.stream(CargoUnloaderBlock.Part.values())
                .map(part -> part.position(BlockPos.ZERO, facing))
                .forEach(positions::add);
            assertEquals(10, positions.size());
            assertFalse(positions.contains(BlockPos.ZERO.above()));
            assertFalse(positions.contains(BlockPos.ZERO
                .relative(facing.getClockWise().getOpposite()).above()));
            assertTrue(positions.contains(BlockPos.ZERO
                .relative(facing.getClockWise()).above()));
        }
    }

    @Test
    void exportedModelAndTextureAreRegistered() throws Exception {
        JsonObject model = JsonParser.parseString(Files.readString(
            ASSETS.resolve("models/block/cargo_unloader/complete.json")))
            .getAsJsonObject();
        assertEquals("cargoverse:block/cargo_unloader",
            model.getAsJsonObject("textures").get("0").getAsString());
        assertEquals(13, model.getAsJsonArray("elements").size());
        var texture = ImageIO.read(ASSETS.resolve(
            "textures/block/cargo_unloader.png").toFile());
        assertNotNull(texture);
        assertEquals(128, texture.getWidth());
        assertEquals(128, texture.getHeight());
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "blockstates/cargo_unloader.json")));
        assertTrue(Files.isRegularFile(ASSETS.resolve(
            "models/item/cargo_unloader.json")));
    }

    @Test
    void onlyAdministratorsCanOpenTheReusedScanEditor() throws Exception {
        String block = Files.readString(JAVA.resolve(
            "block/CargoUnloaderBlock.java"));
        String screen = Files.readString(JAVA.resolve(
            "client/screen/ContainerLoaderAdminScreen.java"));
        String update = Files.readString(JAVA.resolve(
            "network/UpdateCargoUnloaderTradePointPacket.java"));
        assertTrue(block.contains("CargoVerseAdminModeSavedData"));
        assertTrue(block.contains("OpenCargoUnloaderAdminScreenPacket"));
        assertFalse(block.contains("openMenu"));
        assertTrue(screen.contains("this.lang = unloader"));
        assertTrue(screen.contains(
            "screen.cargoverse.cargo_unloader_admin."));
        assertTrue(screen.contains("UpdateCargoUnloaderTradePointPacket"));
        assertTrue(update.contains("CargoVerseAdminModeSavedData"));
        assertTrue(update.contains("distanceToSqr"));
    }
}
