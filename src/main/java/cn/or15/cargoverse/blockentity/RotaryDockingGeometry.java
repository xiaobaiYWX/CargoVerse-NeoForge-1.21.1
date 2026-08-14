package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.UUID;

final class RotaryDockingGeometry {
    private static final double BEARING_REAR_OFFSET = 3.0D / 16.0D;
    private static final double BEARING_UP_OFFSET = 2.0D / 16.0D;
    private static final double CONNECTION_POINT_UP_OFFSET = 4.0D / 16.0D;
    static final double MAX_CAPTURE_AXIS_ANGLE_DEGREES = 30.0D;
    static final double FINAL_LOCK_POSITION_TOLERANCE = 0.25D;
    static final double FINAL_LOCK_AXIS_ANGLE_DEGREES = 5.0D;

    private RotaryDockingGeometry() {
    }

    static double captureDistance(ServerLevel level, DockingEndpoint first, DockingEndpoint second) {
        return globalCenter(level, first).distanceTo(globalCenter(level, second));
    }

    static boolean withinFinalLockTolerance(ServerLevel level, DockingEndpoint first,
                                            DockingEndpoint second) {
        Vec3 firstAnchor = Sable.HELPER.projectOutOfSubLevel(level,
            first.dockingSurfacePosition());
        Vec3 secondAnchor = Sable.HELPER.projectOutOfSubLevel(level,
            second.dockingSurfacePosition());
        return firstAnchor.distanceTo(secondAnchor) <= FINAL_LOCK_POSITION_TOLERANCE
            && bearingAxisAngleDegrees(level, first, second) <= FINAL_LOCK_AXIS_ANGLE_DEGREES;
    }

    /** Ranks candidates before any guidance has changed either structure's pose. */
    static double captureError(ServerLevel level, DockingEndpoint first,
                               DockingEndpoint second) {
        return captureDistance(level, first, second) / RotaryDockingPairingService.CAPTURE_RADIUS
            + bearingAxisAngleDegrees(level, first, second) / MAX_CAPTURE_AXIS_ANGLE_DEGREES;
    }

    static Vec3 bearingPosition(BlockPos pos, Direction facing) {
        return bearingPosition(pos, facing, Direction.UP, BEARING_UP_OFFSET);
    }

    static Vec3 connectionPointBearingPosition(BlockPos pos, Direction facing) {
        return bearingPosition(pos, facing, Direction.UP, CONNECTION_POINT_UP_OFFSET);
    }

    static Vec3 bearingPosition(BlockPos pos, Direction facing, Direction up) {
        return bearingPosition(pos, facing, up, BEARING_UP_OFFSET);
    }

    static Vec3 connectionPointBearingPosition(BlockPos pos, Direction facing, Direction up) {
        return bearingPosition(pos, facing, up, CONNECTION_POINT_UP_OFFSET);
    }

    private static Vec3 bearingPosition(BlockPos pos, Direction facing, Direction up,
                                        double upOffset) {
        Vec3 rear = Vec3.atLowerCornerOf(facing.getNormal()).scale(-BEARING_REAR_OFFSET);
        Vec3 modelUp = Vec3.atLowerCornerOf(up.getNormal()).scale(upOffset);
        return Vec3.atCenterOf(pos).add(rear).add(modelUp);
    }

    static boolean differentBodies(DockingEndpoint first, DockingEndpoint second) {
        SubLevel firstLevel = first.dockingSubLevel();
        SubLevel secondLevel = second.dockingSubLevel();
        if (firstLevel == null || secondLevel == null) return firstLevel != secondLevel;
        UUID firstId = firstLevel.getUniqueId();
        UUID secondId = secondLevel.getUniqueId();
        return firstId != null && secondId != null && !firstId.equals(secondId);
    }

    static boolean bearingAxesWithinCaptureAngle(ServerLevel level, DockingEndpoint first,
                                                 DockingEndpoint second) {
        return bearingAxisAngleDegrees(level, first, second) <= MAX_CAPTURE_AXIS_ANGLE_DEGREES;
    }

    static double bearingAxisAngleDegrees(ServerLevel level, DockingEndpoint first,
                                          DockingEndpoint second) {
        double dot = globalDirection(level, first, first.bearingAxis())
            .dot(globalDirection(level, second, second.bearingAxis()));
        double lineDot = Math.max(-1.0D, Math.min(1.0D, Math.abs(dot)));
        return Math.toDegrees(Math.acos(lineDot));
    }

    static Vec3 globalCenter(ServerLevel level, DockingEndpoint endpoint) {
        return Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(endpoint.dockingBlockPos()));
    }

    static Vector3d localAxis(DockingEndpoint endpoint) {
        var normal = endpoint.bearingAxis().getNormal();
        return new Vector3d(normal.getX(), normal.getY(), normal.getZ());
    }

    static Vector3d vector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

    static Vector3d globalDirection(ServerLevel level, DockingEndpoint endpoint,
                                    Direction localDirection) {
        Vec3 centerLocal = Vec3.atCenterOf(endpoint.dockingBlockPos());
        Vec3 tipLocal = centerLocal.add(Vec3.atLowerCornerOf(localDirection.getNormal()));
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, centerLocal);
        Vec3 tip = Sable.HELPER.projectOutOfSubLevel(level, tipLocal);
        return vector(tip.subtract(center)).normalize();
    }

}
