package cn.or15.cargoverse.client.worldui;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldUiVisibilityTest {
    private static SurfaceAnchor panel(Vec3 offset) {
        return new SurfaceAnchor(BlockPos.ZERO, "main", offset.add(-.5, .5, 0),
            new Vec3(1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1),
            1, 1, 128, 128, Direction.SOUTH);
    }
    private static WorldUiVisibility evaluate(Matrix4f pose, double focal) {
        return WorldUiVisibility.evaluate(panel(Vec3.ZERO), Vec3.ZERO, pose, new Matrix3f(pose).normal(), focal);
    }

    @Test void nearFrontFacingPanelRetainsAllReadableDetails() {
        var visibility = evaluate(new Matrix4f().translation(0, 0, -2), 600);
        assertTrue(visibility.visible());
        assertTrue(visibility.text(9, 1, -1));
        assertTrue(visibility.texture(new SurfaceRect(0, 0, 1, 1), -1));
        assertTrue(visibility.item(new SurfaceRect(0, 0, 16, 16)));
    }

    @Test void backingAndBehindCameraPanelsAreSkipped() {
        assertFalse(evaluate(new Matrix4f().translation(0, 0, -2).rotateY((float) Math.PI), 600).visible());
        assertFalse(evaluate(new Matrix4f().translation(0, 0, 2), 600).visible());
    }

    @Test void cameraRotationMustBeComposedWithTheCameraRelativeBerPose() {
        var camera = new Matrix4f().rotationY((float) Math.PI);
        var ber = new Matrix4f().translation(0, 0, 2).rotateY((float) Math.PI);
        assertTrue(evaluate(camera.mul(ber), 600).visible());
    }

    @Test void facingFollowsTheCompleteParentPoseIncludingRollAndScale() {
        for (float roll : new float[] {0, 1.2f, (float) Math.PI}) {
            var pose = new Matrix4f().translation(0, 0, -3).rotateZ(roll).rotateY(.6f).scale(2, .5f, 3);
            assertTrue(evaluate(pose, 600).visible());
        }
    }

    @Test void unreadableDetailsDisappearBeforeTheWholePanel() {
        var far = evaluate(new Matrix4f().translation(0, 0, -100), 600);
        assertTrue(far.visible());
        assertFalse(far.text(9, 1, -1));
        assertFalse(far.item(new SurfaceRect(0, 0, 16, 16)));
        assertFalse(far.texture(new SurfaceRect(0, 0, 1, 1), -1));
        assertTrue(far.texture(new SurfaceRect(0, 0, 128, 128), -1));
        assertFalse(evaluate(new Matrix4f().translation(0, 0, -1000), 600).visible());
    }

    @Test void thresholdsFollowActualWindowResolutionAndFovRatherThanFixedBlockDistance() {
        var pose = new Matrix4f().translation(0, 0, -30);
        assertFalse(evaluate(pose, 600).text(9, 1, -1));
        assertTrue(evaluate(pose, 1200).text(9, 1, -1));
    }

    @Test void plotCoordinatesAreRebasedBeforeFloatConversion() {
        var offset = new Vec3(29_000_000, 200, -29_000_000);
        var pose = new Matrix4f().translation(0, 0, -3);
        var original = evaluate(pose, 600);
        var moved = WorldUiVisibility.evaluate(panel(offset), offset, pose, new Matrix3f(pose).normal(), 600);
        assertEquals(original, moved);
    }

    @Test void nonPerspectivePassesKeepDetailsAndTransparentCommandsAreSkipped() {
        var kept = evaluate(new Matrix4f().translation(0, 0, -1000), Double.POSITIVE_INFINITY);
        assertTrue(kept.text(9, 1, -1));
        assertFalse(kept.text(9, 1, 0x00FFFFFF));
        assertFalse(kept.texture(new SurfaceRect(0, 0, 128, 128), 0x00FFFFFF));
    }

    @Test void unknownPassDoesNotUseAPerspectiveEyeToCullOrthographicSurfaces() {
        var reversed = new Matrix4f().translation(100, 0, 2).rotateY((float) Math.PI);
        for (double focal : new double[] {Double.POSITIVE_INFINITY, Double.NaN, 0})
            assertTrue(evaluate(reversed, focal).visible());
    }
}
