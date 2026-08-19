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
    void exportedNorthFaceAndPositiveXUseTheDeclaredModelFrame() {
        for (Direction top : Direction.values()) {
            for (Direction front : Direction.values()) {
                if (top.getAxis() == front.getAxis()) continue;
                Direction right = HeavyDockingOrientation.modelRight(front, top);
                var rotation = HeavyDockingOrientation.rotation(front, top);
                var renderedFront = rotation.transform(new org.joml.Vector3f(0.0F, 0.0F, -1.0F));
                var renderedRight = rotation.transform(new org.joml.Vector3f(1.0F, 0.0F, 0.0F));
                assertEquals(front.getStepX(), renderedFront.x, 1.0E-5F);
                assertEquals(front.getStepY(), renderedFront.y, 1.0E-5F);
                assertEquals(front.getStepZ(), renderedFront.z, 1.0E-5F);
                assertEquals(right.getStepX(), renderedRight.x, 1.0E-5F);
                assertEquals(right.getStepY(), renderedRight.y, 1.0E-5F);
                assertEquals(right.getStepZ(), renderedRight.z, 1.0E-5F);
            }
        }
    }
}
