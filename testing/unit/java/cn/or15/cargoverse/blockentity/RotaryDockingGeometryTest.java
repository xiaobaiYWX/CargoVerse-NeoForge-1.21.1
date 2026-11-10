package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RotaryDockingGeometryTest {
    @Test
    void eastFacingBearingUsesModelCoordinateFiveTenEight() {
        Vec3 anchor = RotaryDockingGeometry.bearingPosition(new BlockPos(10, 20, 30), Direction.EAST);

        assertEquals(10.0D + 5.0D / 16.0D, anchor.x, 1.0E-9D);
        assertEquals(20.0D + 10.0D / 16.0D, anchor.y, 1.0E-9D);
        assertEquals(30.0D + 8.0D / 16.0D, anchor.z, 1.0E-9D);
    }

    @Test
    void bearingOffsetRotatesWithHorizontalFacing() {
        BlockPos pos = new BlockPos(10, 20, 30);

        assertEquals(30.0D + 5.0D / 16.0D,
            RotaryDockingGeometry.bearingPosition(pos, Direction.SOUTH).z, 1.0E-9D);
        assertEquals(10.0D + 11.0D / 16.0D,
            RotaryDockingGeometry.bearingPosition(pos, Direction.WEST).x, 1.0E-9D);
        assertEquals(30.0D + 11.0D / 16.0D,
            RotaryDockingGeometry.bearingPosition(pos, Direction.NORTH).z, 1.0E-9D);
    }

    @Test
    void connectionPointBearingUsesModelCoordinateFiveTwelveEight() {
        Vec3 anchor = RotaryDockingGeometry.connectionPointBearingPosition(
            new BlockPos(10, 20, 30), Direction.EAST);

        assertEquals(10.0D + 5.0D / 16.0D, anchor.x, 1.0E-9D);
        assertEquals(20.0D + 12.0D / 16.0D, anchor.y, 1.0E-9D);
        assertEquals(30.0D + 8.0D / 16.0D, anchor.z, 1.0E-9D);
    }
}
