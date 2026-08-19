package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

final class HeavyDockingOrientationTest {
    @Test
    void flatPlacementFrameKeepsTheSecondHalfOnTheSameYLevel() {
        for (Direction forward : Direction.Plane.HORIZONTAL) {
            assertEquals(0, forward.getStepY());
            assertNotEquals(forward.getAxis(), Direction.UP.getAxis());
        }
    }

    @Test
    void wrenchRotationStaysInsideTheMountingPlane() {
        Direction forward = Direction.NORTH;
        for (int turn = 0; turn < 4; turn++) {
            forward = HeavyDockingOrientation.rotateClockwise(forward, Direction.UP);
            assertEquals(0, forward.getStepY());
        }
        assertEquals(Direction.NORTH, forward);

        forward = Direction.UP;
        for (int turn = 0; turn < 4; turn++) {
            forward = HeavyDockingOrientation.rotateClockwise(forward, Direction.EAST);
            assertEquals(0, forward.getStepX());
        }
        assertEquals(Direction.UP, forward);
    }

    @Test
    void legacyParallelAxesResolveToAStablePerpendicularFrame() {
        assertEquals(Direction.NORTH,
            HeavyDockingOrientation.resolvedUp(Direction.UP, Direction.UP));
        assertEquals(Direction.UP,
            HeavyDockingOrientation.resolvedUp(Direction.EAST, Direction.EAST));
        assertDoesNotThrow(() -> HeavyDockingOrientation.rotation(Direction.UP, Direction.UP));
        assertNotEquals(Direction.UP,
            HeavyDockingOrientation.rotateClockwise(Direction.UP, Direction.UP));
    }

    @Test
    void modelNorthFacesPlayerWhileStructuralAxisStaysInMountingPlane() {
        assertEquals(Direction.WEST,
            HeavyDockingOrientation.forwardForModelFront(Direction.SOUTH, Direction.UP));
        assertEquals(Direction.EAST,
            HeavyDockingOrientation.forwardForModelFront(Direction.NORTH, Direction.UP));
        assertEquals(Direction.DOWN,
            HeavyDockingOrientation.forwardForModelFront(Direction.NORTH, Direction.EAST));
    }
}
