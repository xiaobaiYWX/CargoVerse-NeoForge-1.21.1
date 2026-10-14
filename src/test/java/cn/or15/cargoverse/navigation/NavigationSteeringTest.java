package cn.or15.cargoverse.navigation;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import static org.junit.jupiter.api.Assertions.*;

class NavigationSteeringTest {
    @Test void horizontalHeadingFollowsRotatedWorldFront() {
        assertEquals(90, NavigationSteering.headingError(new Vec3(0, 0, -1), new Vec3(1, 0, 0)));
        assertEquals(-90, NavigationSteering.headingError(new Vec3(0, 0, -1), new Vec3(-1, 0, 0)));
        assertEquals(0, NavigationSteering.headingError(new Vec3(1, 0, 0), new Vec3(10, 100, 0)));
        assertEquals(90, NavigationSteering.headingError(new Vec3(1, 0, 0), new Vec3(0, 0, 10)));
        assertEquals(0, NavigationSteering.headingError(new Vec3(1, 0, 0), new Vec3(0, 5, 0)));
    }
    @Test void localHeadingSurvivesVehicleYawPitchRollAndEveryBlockFacing() {
        var orientation = new Quaterniond().rotationYXZ(
            Math.toRadians(73), Math.toRadians(31), Math.toRadians(-24));
        var original = new Quaterniond(orientation);
        for (Vec3 front : new Vec3[]{new Vec3(0, 0, -1), new Vec3(1, 0, 0),
            new Vec3(0, 0, 1), new Vec3(-1, 0, 0)}) {
            for (double angle : new double[]{-179, -90, -15, -1.5, 0, 1.5, 15, 90, 179}) {
                double radians = Math.toRadians(angle);
                // Minecraft positive heading is clockwise, opposite JOML's positive Y rotation.
                Vec3 localDelta = new Vec3(
                    (front.x * Math.cos(radians) - front.z * Math.sin(radians)) * 100,
                    47, (front.x * Math.sin(radians) + front.z * Math.cos(radians)) * 100);
                Vector3d worldDelta = orientation.transform(
                    new Vector3d(localDelta.x, localDelta.y, localDelta.z));
                assertEquals(angle, NavigationSteering.headingError(front,
                    new Vec3(worldDelta.x, worldDelta.y, worldDelta.z), orientation), 1.0e-9);
            }
        }
        assertEquals(original, orientation, "Must not mutate Sable's live orientation");
    }

    @Test void tiltedVehicleUsesItsOwnPlaneNotTheWorldHorizontalPlane() {
        var orientation = new Quaterniond().rotationZ(Math.toRadians(60));
        var front = new Vec3(0, 0, -1);
        Vector3d worldDelta = orientation.transform(new Vector3d(100, 100, -100));
        var delta = new Vec3(worldDelta.x, worldDelta.y, worldDelta.z);
        assertEquals(45, NavigationSteering.headingError(front, delta, orientation), 1.0e-9);
        assertTrue(NavigationSteering.headingError(front, delta) < 0,
            "World flattening can incorrectly reverse steering on a tilted vehicle");
    }

    @Test void verticalOrCoincidentLocalTargetDoesNotSteer() {
        var orientation = new Quaterniond().rotationYXZ(0.4, 0.6, -0.5);
        Vector3d worldDelta = orientation.transform(new Vector3d(0, 100, 0));
        var front = new Vec3(0, 0, -1);
        assertEquals(0, NavigationSteering.headingError(front,
            new Vec3(worldDelta.x, worldDelta.y, worldDelta.z), orientation));
        assertEquals(0, NavigationSteering.headingError(front, Vec3.ZERO, orientation));
    }
}
