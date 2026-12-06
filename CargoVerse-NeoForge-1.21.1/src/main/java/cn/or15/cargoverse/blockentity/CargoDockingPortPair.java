package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import static cn.or15.cargoverse.blockentity.CargoDockingPairingService.MAGNET_PAIR_DISTANCE;

final class CargoDockingPortPair {
    private static final double MIN_GUIDE_VELOCITY = 0.06D;
    private static final double MAX_GUIDE_VELOCITY = 0.28D;

    private CargoDockingPortPair() {
    }

    static boolean guideTogether(Level level, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        if (!(first.getLatestSubLevel() instanceof ServerSubLevel firstSubLevel)
            || !(second.getLatestSubLevel() instanceof ServerSubLevel secondSubLevel)) {
            return false;
        }

        Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getDockingSurfacePosition());
        Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getDockingSurfacePosition());
        Vec3 deltaTip = secondTip.subtract(firstTip);
        double distance = deltaTip.length();
        if (distance > MAGNET_PAIR_DISTANCE) {
            return false;
        }
        if (distance < 1.0E-4D) {
            return false;
        }

        Vec3 direction = deltaTip.scale(1.0D / distance);
        double proximity = 1.0D - distance / MAGNET_PAIR_DISTANCE;
        double strength = MIN_GUIDE_VELOCITY + (MAX_GUIDE_VELOCITY - MIN_GUIDE_VELOCITY) * proximity;
        Vector3d firstVelocity = new Vector3d(direction.x, direction.y, direction.z).mul(strength);
        Vector3d secondVelocity = new Vector3d(firstVelocity).negate();
        Vector3d zeroAngular = new Vector3d();

        RigidBodyHandle.of(firstSubLevel).addLinearAndAngularVelocity(firstVelocity, zeroAngular);
        RigidBodyHandle.of(secondSubLevel).addLinearAndAngularVelocity(secondVelocity, zeroAngular);
        return true;
    }
}
