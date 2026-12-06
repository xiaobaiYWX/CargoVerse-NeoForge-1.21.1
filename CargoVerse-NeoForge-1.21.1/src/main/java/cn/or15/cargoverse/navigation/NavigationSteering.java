package cn.or15.cargoverse.navigation;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** Horizontal heading math, independent of Create networks and client screens. */
public final class NavigationSteering {
    /** Positive angles are clockwise (right) viewed from above the local steering plane. */
    public static double headingError(Vec3 forward, Vec3 targetDelta) {
        if (forward.horizontalDistanceSqr() < 1.0e-12D
            || targetDelta.horizontalDistanceSqr() < 1.0e-12D) return 0.0D;
        return Math.toDegrees(Math.atan2(
            forward.x * targetDelta.z - forward.z * targetDelta.x,
            forward.x * targetDelta.x + forward.z * targetDelta.z));
    }

    /**
     * Like Simulated's navigation table: undo the vehicle rotation before projecting onto its
     * local horizontal plane. Flattening in world space first loses pitch/roll information.
     * The quaternion belongs to Sable and must not be mutated.
     */
    public static double headingError(Vec3 localForward, Vec3 worldTargetDelta,
                                      Quaterniondc vehicleOrientation) {
        Vector3d localDelta = vehicleOrientation.transformInverse(
            new Vector3d(worldTargetDelta.x, worldTargetDelta.y, worldTargetDelta.z));
        return headingError(localForward, new Vec3(localDelta.x, localDelta.y, localDelta.z));
    }

    private NavigationSteering() {}
}
