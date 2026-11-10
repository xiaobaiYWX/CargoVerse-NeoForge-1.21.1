package cn.or15.cargoverse.client.gui.instrument;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Vector3f;

class HolographicProjectionTest {
    @Test
    void settingsRequireFinitePositiveScaleAndNonNegativeHeight() {
        assertDoesNotThrow(() -> new HolographicProjection.Settings(
            0.04F, 0.10D, 90.0F));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.0F, 0.10D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(Float.NaN, 0.10D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F, -0.01D));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F,
                Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F,
                0.10D, Float.NaN));
        assertThrows(IllegalArgumentException.class,
            () -> new HolographicProjection.Settings(0.04F, 0.10D, 0, Direction.UP));
    }

    @Test
    void modelYawFollowsTheSameLocalFacingAsTheTerminalAndRetainsItsAuthoredOffset() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var snapshot = new CargoStructurePreviewSnapshot(5, 3, 9, 0, java.util.List.of());
            var base = new Vec3(-0.5, 1, 0.4);
            for (float yaw : new float[]{0, 90, -45}) {
                var settings = new HolographicProjection.Settings(0.5F, 0.1, yaw, facing);
                var poses = new PoseStack();
                HolographicProjection.applyModelTransform(snapshot, poses, base, settings);
                var center = poses.last().pose().transformPosition(2.5f, 0, 4.5f, new Vector3f());
                assertEquals(base.x, center.x, 1e-6);
                assertEquals(base.y + HolographicProjection.BASE_HEIGHT + 0.1, center.y, 1e-6);
                assertEquals(base.z, center.z, 1e-6);
                var actual = poses.last().pose().transformDirection(1, 0, 0, new Vector3f());
                var relative = new Vector3f(1, 0, 0).rotate(Axis.YP.rotationDegrees(yaw));
                var expected = WorldUiSurfaceTransforms.rotateVectorForFacing(new Vec3(relative.x, relative.y, relative.z), facing).scale(0.5);
                assertEquals(expected.x, actual.x, 1e-6);
                assertEquals(expected.y, actual.y, 1e-6);
                assertEquals(expected.z, actual.z, 1e-6);
            }
        }
    }

    @Test
    void localFacingComposesWithAnAlreadyTiltedHostInsteadOfReadingWorldHeading() {
        var snapshot = new CargoStructurePreviewSnapshot(2, 3, 4, 0, java.util.List.of());
        var poses = new PoseStack();
        var tilt = Axis.ZP.rotationDegrees(180);
        poses.mulPose(tilt);
        var settings = new HolographicProjection.Settings(1, 0, 0, Direction.EAST);
        HolographicProjection.applyModelTransform(snapshot, poses, Vec3.ZERO, settings);
        var actual = poses.last().pose().transformDirection(0, 0, -1, new Vector3f());
        var expected = new Vector3f(1, 0, 0).rotate(tilt);
        assertEquals(expected.x, actual.x, 1e-6);
        assertEquals(expected.y, actual.y, 1e-6);
        assertEquals(expected.z, actual.z, 1e-6);
    }
}
