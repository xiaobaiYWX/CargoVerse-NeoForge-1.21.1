package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiSurfaceGeometryTest {
    @Test
    void cachedBasisMatchesOriginalSurfaceMathForTiltedNonSquareCanvasesAndMovingRenderOrigins() {
        double angle = Math.toRadians(33);
        Vec3 right = new Vec3(Math.cos(angle), Math.sin(angle), 0);
        Vec3 down = new Vec3(0, 0, 1);
        var anchor = new SurfaceAnchor(BlockPos.ZERO, "tilted", new Vec3(5000.3, 82.1, -300.25),
            right, down, down.cross(right), 2.7, 1.3, 512, 123, Direction.NORTH);
        var geometry = WorldUiSurfaceGeometry.of(anchor);
        assertSame(geometry, WorldUiSurfaceGeometry.of(anchor));
        var originalBasis = new org.joml.Matrix4f(geometry.textBasis);
        for (Vec3 renderOrigin : new Vec3[] {Vec3.ZERO, new Vec3(5000, 82, -301), new Vec3(-42, 17, 94)}) {
            for (double x : new double[] {0, 111.3, 512}) {
                for (double y : new double[] {0, 99.2, 123}) {
                    var expected = anchor.point(x, y, 0.002).subtract(renderOrigin);
                    var actual = geometry.point(geometry.origin.subtract(renderOrigin), x, y, 0.002);
                    assertEquals(expected.x, actual.x, 1e-9);
                    assertEquals(expected.y, actual.y, 1e-9);
                    assertEquals(expected.z, actual.z, 1e-9);
                }
            }
        }
        var poses = new com.mojang.blaze3d.vertex.PoseStack();
        poses.mulPose(geometry.textBasis);
        assertEquals(originalBasis, geometry.textBasis);
        WorldUiSurfaceGeometry.clear();
        assertNotSame(geometry, WorldUiSurfaceGeometry.of(anchor));
    }
}
