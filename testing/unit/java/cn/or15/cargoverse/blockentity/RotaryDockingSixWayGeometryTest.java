package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class RotaryDockingSixWayGeometryTest {
    private static final double EPSILON = 1.0E-9D;

    @Test
    void interfaceAnchorUsesExplicitPlacementFrame() {
        assertVec(new Vec3(5.0D / 16.0D, 0.5D, 10.0D / 16.0D),
            RotaryDockingGeometry.bearingPosition(
                BlockPos.ZERO, Direction.EAST, Direction.SOUTH));
        assertVec(new Vec3(11.0D / 16.0D, 0.5D, 6.0D / 16.0D),
            RotaryDockingGeometry.bearingPosition(
                BlockPos.ZERO, Direction.WEST, Direction.NORTH));
    }

    @Test
    void connectionPointKeepsItsDistinctOffsetInTheSameFrame() {
        assertVec(new Vec3(5.0D / 16.0D, 0.5D, 12.0D / 16.0D),
            RotaryDockingGeometry.connectionPointBearingPosition(
                BlockPos.ZERO, Direction.EAST, Direction.SOUTH));
        assertVec(new Vec3(11.0D / 16.0D, 0.5D, 4.0D / 16.0D),
            RotaryDockingGeometry.connectionPointBearingPosition(
                BlockPos.ZERO, Direction.WEST, Direction.NORTH));
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, EPSILON);
        assertEquals(expected.y, actual.y, EPSILON);
        assertEquals(expected.z, actual.z, EPSILON);
    }
}
