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

    static boolean directionsOpposed(ServerLevel level, CargoDockingPortBlockEntity first,
                                      CargoDockingPortBlockEntity second) {
        return globalDirection(level, first).dot(globalDirection(level, second)) <= FACING_DOT_TOLERANCE;
    }

    static Quaterniond targetRelativeOrientation(ServerLevel level, CargoDockingPortBlockEntity first,
                                                  CargoDockingPortBlockEntity second,
                                                  ServerSubLevel firstBody, ServerSubLevel secondBody) {
        Vector3d firstNormal = globalDirection(level, first);
        Vector3d secondNormal = globalDirection(level, second);
        Vector3d targetNormal = new Vector3d(firstNormal).negate();
        Quaterniond normalDelta = new Quaterniond().rotationTo(secondNormal, targetNormal);
        Vector3d targetUp = projectedOntoPlane(globalUp(level, first), targetNormal);
        Vector3d rotatedSecondUp = normalDelta.transform(globalUp(level, second), new Vector3d());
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

    private static Vector3d globalDirection(ServerLevel level, CargoDockingPortBlockEntity port) {
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(port.getBlockPos()));
        Vec3 direction = Sable.HELPER.projectOutOfSubLevel(level,
            Vec3.atCenterOf(port.getBlockPos()).add(Vec3.atLowerCornerOf(port.getFacing().getNormal()))).subtract(center);
        if (direction.lengthSqr() < 1.0E-6D) direction = Vec3.atLowerCornerOf(port.getFacing().getNormal());
        return vector(direction).normalize();
    }

    private static Vector3d globalUp(ServerLevel level, CargoDockingPortBlockEntity port) {
        Vec3 localCenter = Vec3.atCenterOf(port.getBlockPos());
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, localCenter);
        Vec3 direction = Sable.HELPER.projectOutOfSubLevel(level,
            localCenter.add(localUp(port.getFacing()))).subtract(center);
        if (direction.lengthSqr() < 1.0E-6D) direction = localUp(port.getFacing());
        return vector(direction).normalize();
    }

    private static Vec3 localUp(Direction facing) {
        Direction up = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        return Vec3.atLowerCornerOf(up.getNormal());
    }

    private static Vector3d projectedOntoPlane(Vector3d vector, Vector3d normal) {
        return vector.sub(new Vector3d(normal).mul(vector.dot(normal)));
    }
}
