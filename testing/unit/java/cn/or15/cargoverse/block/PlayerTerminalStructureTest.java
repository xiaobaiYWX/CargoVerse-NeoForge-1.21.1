package cn.or15.cargoverse.block;

import cn.or15.cargoverse.worldui.WorldUiPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PlayerTerminalStructureTest {
    private static final BlockPos CONTROLLER = new BlockPos(10, 20, 30);

    @Test void warehouseMastKeepsItsCornerOnTheGroundForEveryFacing() {
        for (var facing : Direction.Plane.HORIZONTAL) {
            var ground = PlayerWarehouseTerminalBlock.Part.BOTTOM_BACK_RIGHT.position(CONTROLLER, facing);
            assertEquals(ground.above(2), PlayerWarehouseTerminalBlock.Part.MAST.position(CONTROLLER, facing));
            var positions = new java.util.HashSet<BlockPos>();
            for (var part : PlayerWarehouseTerminalBlock.Part.values()) {
                var pos = part.position(CONTROLLER, facing);
                assertTrue(positions.add(pos), "Duplicate warehouse member");
                assertTrue(pos.getY() >= CONTROLLER.getY() && pos.getY() <= CONTROLLER.getY() + 2);
            }
            assertEquals(16, positions.size());
        }
    }

    @Test
    void coreReservesItsFrontRow() {
        assertFrontRow(
            PlayerTradePointBlock.Part.FRONT_EXTENSION_LEFT.position(
                CONTROLLER, Direction.NORTH),
            PlayerTradePointBlock.Part.FRONT_EXTENSION_CENTER.position(
                CONTROLLER, Direction.NORTH),
            PlayerTradePointBlock.Part.FRONT_EXTENSION_RIGHT.position(
                CONTROLLER, Direction.NORTH));
        assertEquals(9, PlayerTradePointBlock.Part.values().length);

    }

    @Test
    void beaconPartsFillAThreeByThreePlaneAndRouteToTheirController() {
        assertEquals(CONTROLLER.west(),
            PlayerTradeBeaconBlock.Part.BOTTOM_LEFT.position(
                CONTROLLER, Direction.NORTH));
        assertEquals(CONTROLLER.east().above(2),
            PlayerTradeBeaconBlock.Part.TOP_RIGHT.position(
                CONTROLLER, Direction.NORTH));
        assertEquals(CONTROLLER.north().above(),
            PlayerTradeBeaconBlock.Part.MIDDLE_LEFT.position(
                CONTROLLER, Direction.EAST));
        assertEquals(9, PlayerTradeBeaconBlock.Part.values().length);
        assertTrue(WorldUiPart.class.isAssignableFrom(
            PlayerTradeBeaconBlock.class));
    }

    @Test
    void beaconPartNamesRemainStableForBlockStates() {
        assertEquals("controller",
            PlayerTradeBeaconBlock.Part.CONTROLLER.getSerializedName());
        assertEquals("top_left",
            PlayerTradeBeaconBlock.Part.TOP_LEFT.getSerializedName());
    }

    private static void assertFrontRow(BlockPos left, BlockPos center,
                                       BlockPos right) {
        assertEquals(CONTROLLER.north().west(), left);
        assertEquals(CONTROLLER.north(), center);
        assertEquals(CONTROLLER.north().east(), right);
    }
}
