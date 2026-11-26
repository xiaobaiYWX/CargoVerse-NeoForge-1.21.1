package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.UUID;

/** Pure coordinate and orientation operations for docking ports. */
final class CargoDockingGeometry {
    private static final double FACING_DOT_TOLERANCE = -0.96D;

    private CargoDockingGeometry() {}

    static boolean tipsWithin(ServerLevel level, CargoDockingPortBlockEntity first,
                              CargoDockingPortBlockEntity second, double distance) {
        return tipDistance(level, first, second) <= distance;
    }

    static double tipDistance(ServerLevel level, CargoDockingPortBlockEntity first,
                              CargoDockingPortBlockEntity second) {
        Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getDockingSurfacePosition());
        Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getDockingSurfacePosition());
        return firstTip.distanceTo(secondTip);
    }

    static boolean directionsOpposed(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        var firstBody = first.getLatestSubLevel();
        var secondBody = second.getLatestSubLevel();
        return firstBody != null && secondBody != null
            && worldDirection(firstBody, first.getFacing()).dot(worldDirection(secondBody, second.getFacing()))
                <= FACING_DOT_TOLERANCE;
    }

    static Quaterniond targetRelativeOrientation(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second,
                                                  ServerSubLevel firstBody, ServerSubLevel secondBody) {
        Vector3d firstNormal = worldDirection(firstBody, first.getFacing());
        Vector3d secondNormal = worldDirection(secondBody, second.getFacing());
        Vector3d targetNormal = new Vector3d(firstNormal).negate();
        Quaterniond normalDelta = new Quaterniond().rotationTo(secondNormal, targetNormal);
        Vector3d targetUp = projectedOntoPlane(worldDirection(firstBody, localUp(first.getFacing())), targetNormal);
        Vector3d rotatedSecondUp = normalDelta.transform(worldDirection(secondBody, localUp(second.getFacing())));
        rotatedSecondUp = projectedOntoPlane(rotatedSecondUp, targetNormal);
        if (targetUp.lengthSquared() > 1.0E-6D && rotatedSecondUp.lengthSquared() > 1.0E-6D) {
            targetUp.normalize();
            rotatedSecondUp.normalize();
            double angle = Math.acos(Math.max(-1.0D, Math.min(1.0D, rotatedSecondUp.dot(targetUp))));
            if (new Vector3d(rotatedSecondUp).cross(targetUp).dot(targetNormal) < 0.0D) angle = -angle;
            double quarterTurn = Math.PI / 2.0D;
            angle -= Math.rint(angle / quarterTurn) * quarterTurn;
            normalDelta = new Quaterniond().rotateAxis(angle, targetNormal.x, targetNormal.y, targetNormal.z)
                .mul(normalDelta);
        }
        return new Quaterniond(firstBody.logicalPose().orientation()).invert()
            .mul(normalDelta).mul(secondBody.logicalPose().orientation());
    }

    static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == second) return true;
        if (first == null || second == null) return false;
        UUID firstId = first.getUniqueId();
        return firstId != null && firstId.equals(second.getUniqueId());
    }

    static Vector3d vector(Vec3 vec) { return new Vector3d(vec.x, vec.y, vec.z); }

    private static Vector3d worldDirection(SubLevel structure, Direction local) {
        return structure.logicalPose().orientation()
            .transform(new Vector3d(local.getStepX(), local.getStepY(), local.getStepZ()));
    }

    private static Direction localUp(Direction facing) {
        return facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    private static Vector3d projectedOntoPlane(Vector3d vector, Vector3d normal) {
        return vector.sub(new Vector3d(normal).mul(vector.dot(normal)));
    }
}
