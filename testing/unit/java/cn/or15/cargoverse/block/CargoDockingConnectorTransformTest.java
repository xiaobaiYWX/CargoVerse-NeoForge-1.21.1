package cn.or15.cargoverse.block;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingConnectorTransformTest {
    private static final double EPSILON = 1.0E-9D;

    @Test
    void twoLogicalSlotsAreRepeatedAcrossExactlyFourSideFaces() {
        double outside = -0.5D / 16.0D;
        double opposite = 1.0D - outside;
        double firstNear = 2.0D / 16.0D;
        double firstFar = 1.0D - firstNear;
        double secondNear = 2.0D / 16.0D;
        double secondFar = 1.0D - secondNear;

        assertPosition(true, 0, firstNear, 11.0D / 16.0D, outside);
        assertPosition(true, 1, outside, 11.0D / 16.0D, firstFar);
        assertPosition(true, 2, firstFar, 11.0D / 16.0D, opposite);
        assertPosition(true, 3, opposite, 11.0D / 16.0D, firstNear);

        assertPosition(false, 0, secondNear, 5.0D / 16.0D, outside);
        assertPosition(false, 1, outside, 5.0D / 16.0D, secondFar);
        assertPosition(false, 2, secondFar, 5.0D / 16.0D, opposite);
        assertPosition(false, 3, opposite, 5.0D / 16.0D, secondNear);
    }

    private static void assertPosition(boolean first, int side, double x, double y, double z) {
        Vec3 actual = CargoDockingConnectorTransform.canonicalSlotPosition(first, side);
        assertEquals(x, actual.x, EPSILON);
        assertEquals(y, actual.y, EPSILON);
        assertEquals(z, actual.z, EPSILON);
    }
}
