package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.SixWayFacingBlock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.UUID;

final class FreightMagnetGeometry {
    static final double SEARCH_RANGE = 5.0D;
    private static final double MAGNET_LOCK_CLEARANCE = 1.5D / 16.0D;
    private static final double MIN_GUIDE_VELOCITY = 0.12D;
    private static final double MAX_GUIDE_VELOCITY = 0.56D;

    private FreightMagnetGeometry() {
    }

    static Vec3 surfacePosition(FreightMagnetBlockEntity magnet) {
        if (magnet.isBoard() && magnet.getLevel() != null) {
            AABB bounds = magnet.getBlockState().getCollisionShape(magnet.getLevel(), magnet.getBlockPos()).bounds();
            return new Vec3(
                magnet.getBlockPos().getX() + (bounds.minX + bounds.maxX) * 0.5D,
                magnet.getBlockPos().getY() + (bounds.minY + bounds.maxY) * 0.5D,
                magnet.getBlockPos().getZ() + (bounds.minZ + bounds.maxZ) * 0.5D);
        }
        return Vec3.atCenterOf(magnet.getBlockPos())
            .add(Vec3.atLowerCornerOf(facing(magnet).getNormal()).scale(0.5D + MAGNET_LOCK_CLEARANCE));
    }

    static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == null || second == null) return false;
        if (first == second) return true;
        UUID firstId = first.getUniqueId();
        UUID secondId = second.getUniqueId();
        return firstId != null && firstId.equals(secondId);
    }

    static double globalTipDistance(ServerLevel level, FreightMagnetBlockEntity first,
                                    FreightMagnetBlockEntity second) {
        return Sable.HELPER.projectOutOfSubLevel(level, surfacePosition(first))
            .distanceTo(Sable.HELPER.projectOutOfSubLevel(level, surfacePosition(second)));
    }

    static Vector3d globalDirection(ServerLevel level, FreightMagnetBlockEntity magnet) {
        Vec3 center = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(magnet.getBlockPos()));
        Vec3 reference = Vec3.atCenterOf(magnet.getBlockPos())
            .add(Vec3.atLowerCornerOf(facing(magnet).getNormal()).scale(0.5D));
        Vec3 tip = Sable.HELPER.projectOutOfSubLevel(level, reference);
        Vec3 direction = tip.subtract(center);
        return new Vector3d(direction.x, direction.y, direction.z).normalize();
    }

    static boolean guideTogether(ServerLevel level, FreightMagnetBlockEntity first,
                                 FreightMagnetBlockEntity second) {
        if (!(first.getSubLevel() instanceof ServerSubLevel firstLevel)
            || !(second.getSubLevel() instanceof ServerSubLevel secondLevel)) return false;
        Vec3 delta = Sable.HELPER.projectOutOfSubLevel(level, surfacePosition(second))
            .subtract(Sable.HELPER.projectOutOfSubLevel(level, surfacePosition(first)));
        double distance = delta.length();
        if (distance < 1.0E-4D || distance > SEARCH_RANGE) return false;
        Vec3 direction = delta.scale(1.0D / distance);
        double proximity = 1.0D - Math.min(1.0D, distance / SEARCH_RANGE);
        double strength = MIN_GUIDE_VELOCITY + (MAX_GUIDE_VELOCITY - MIN_GUIDE_VELOCITY) * proximity;
        Vector3d velocity = new Vector3d(direction.x, direction.y, direction.z).mul(strength);
        Vector3d zero = new Vector3d();
        RigidBodyHandle.of(firstLevel).addLinearAndAngularVelocity(velocity, zero);
        RigidBodyHandle.of(secondLevel).addLinearAndAngularVelocity(new Vector3d(velocity).negate(), zero);
        return true;
    }

    static Vector3d toVector(Vec3 vec) {
        return new Vector3d(vec.x, vec.y, vec.z);
    }

    private static Direction facing(FreightMagnetBlockEntity magnet) {
        return magnet.getBlockState().getValue(SixWayFacingBlock.FACING);
    }
}
