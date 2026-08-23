package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.block.TradeMapTableOrientation;
import cn.or15.cargoverse.block.TradeMapTableStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapTableSurfaceTest {
    private static final double EPSILON = 1.0E-6D;

    @Test
    void everyFacingMapsTextAxesToTheChartPlane() {
        for (Direction facing : Direction.values()) {
            TradeMapTableSurface surface = TradeMapTableSurface.create(
                structure(facing));
            Vector3f textRight = surface.textBasis().transformDirection(
                new Vector3f(1.0F, 0.0F, 0.0F));
            Vector3f textDown = surface.textBasis().transformDirection(
                new Vector3f(0.0F, 1.0F, 0.0F));
            assertDirection(surface.right(), textRight);
            assertDirection(surface.down(), textDown);
        }
    }

    @Test
    void normalizedSurfaceCoordinatesSpanTheDrawableArea() {
        TradeMapTableSurface surface = TradeMapTableSurface.create(
            structure(Direction.NORTH));
        Vec3 horizontal = surface.point(1.0D, 0.0D, 0.0D)
            .subtract(surface.point(0.0D, 0.0D, 0.0D));
        Vec3 vertical = surface.point(0.0D, 1.0D, 0.0D)
            .subtract(surface.point(0.0D, 0.0D, 0.0D));
        assertVec(surface.right().scale(surface.drawableSize()), horizontal);
        assertVec(surface.down().scale(surface.drawableSize()), vertical);
    }

    private static TradeMapTableStructure structure(Direction facing) {
        return new TradeMapTableStructure(BlockPos.ZERO, facing,
            TradeMapTableOrientation.right(facing),
            TradeMapTableOrientation.down(facing), 2,
            Vec3.atCenterOf(BlockPos.ZERO), new AABB(BlockPos.ZERO));
    }

    private static void assertDirection(Vec3 expected, Vector3f actual) {
        assertEquals(expected.x, actual.x, EPSILON);
        assertEquals(expected.y, actual.y, EPSILON);
        assertEquals(expected.z, actual.z, EPSILON);
    }

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.x, actual.x, EPSILON);
        assertEquals(expected.y, actual.y, EPSILON);
        assertEquals(expected.z, actual.z, EPSILON);
    }
}
