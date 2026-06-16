package cn.or15.vstrade.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetPair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public class CargoDockingPortPair extends MagnetPair<CargoDockingPortBlockEntity> {
    private static final double GUIDE_RANGE = 5.0D;
    private static final double MIN_GUIDE_VELOCITY = 0.03D;
    private static final double MAX_GUIDE_VELOCITY = 0.14D;
    private static final double LINEAR_ACCELERATION_LIMIT = 20.0D;
    private static final double ANGULAR_ACCELERATION_LIMIT = 20.0D;

    public CargoDockingPortPair(Level level, BlockPos blockPos1, BlockPos blockPos2) {
        super(level, blockPos1, blockPos2);
    }

    @Override
    public void tick() {
        if (!this.alive) {
            return;
        }
        this.tryDock();
    }

    @Override
    public void physicsTick(double delta) {
        if (!(this.level.getBlockEntity(this.blockPos1) instanceof CargoDockingPortBlockEntity first)
            || !(this.level.getBlockEntity(this.blockPos2) instanceof CargoDockingPortBlockEntity second)) {
            this.alive = false;
            return;
        }

        if (!first.canPairWith(second)) {
            this.alive = false;
            return;
        }
        if (!first.canGuideWith(second, GUIDE_RANGE)) {
            return;
        }
        if (first.canLockWith(second)) {
            first.setDock(second);
            this.alive = false;
            return;
        }

        guideTogether(this.level, first, second);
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
        if (distance > GUIDE_RANGE) {
            return false;
        }
        if (distance < 1.0E-4D) {
            return false;
        }

        Vec3 direction = deltaTip.scale(1.0D / distance);
        double proximity = 1.0D - Math.min(1.0D, distance / GUIDE_RANGE);
        double strength = MIN_GUIDE_VELOCITY + (MAX_GUIDE_VELOCITY - MIN_GUIDE_VELOCITY) * proximity;
        Vector3d firstVelocity = new Vector3d(direction.x, direction.y, direction.z).mul(strength);
        Vector3d secondVelocity = new Vector3d(firstVelocity).negate();
        Vector3d zeroAngular = new Vector3d();

        RigidBodyHandle.of(firstSubLevel).addLinearAndAngularVelocity(firstVelocity, zeroAngular);
        RigidBodyHandle.of(secondSubLevel).addLinearAndAngularVelocity(secondVelocity, zeroAngular);
        return true;
    }

    private void tryDock() {
        if (!(this.level.getBlockEntity(this.blockPos1) instanceof CargoDockingPortBlockEntity first)
            || !(this.level.getBlockEntity(this.blockPos2) instanceof CargoDockingPortBlockEntity second)) {
            this.alive = false;
            return;
        }

        if (!first.canPairWith(second)) {
            this.alive = false;
            return;
        }

        if (!first.canLockWith(second)) {
            return;
        }

        first.setDock(second);
        this.alive = false;
    }

    static Vector3d relativeTipPosition(CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second, Vector3d target) {
        return MagnetPair.getRelativePosition(first, second, first.getTipPosition(), second.getTipPosition(), target);
    }

    @Override
    protected boolean canConnect(Vector3d relativePosition, Vector3d moment1, Vector3d moment2) {
        return relativePosition.lengthSquared() < 9.0D && moment1.dot(moment2) < -0.65D;
    }

    @Override
    protected double forceDistanceScale(double distance, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        double clampedDistance = Math.max(0.35D, distance);
        return 4.0D / clampedDistance;
    }

    @Override
    protected double torqueDistanceScale(double distance, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        double scaledDistance = 1.0D + Math.max(0.0D, distance - 0.5D);
        scaledDistance *= scaledDistance;
        return 1.0D / scaledDistance;
    }

    @Override
    protected Vector3d getForce(PairData data, Vector3d target) {
        double distance = data.distance();
        if (distance < 1.0E-4D) {
            return target.zero();
        }

        return target.set(data.relativePosition())
            .normalize()
            .mul(data.forceScale());
    }

    @Override
    protected Vector3d getTorque(PairData data, Vector3d target) {
        return target.zero();
    }

    @Override
    protected Vector3d getSymmetricTorque(PairData data, Vector3d target) {
        return target.zero();
    }

    @Override
    public double getDampingRatio() {
        return 0.0D;
    }

    @Override
    public double getAccelerationLimit() {
        return LINEAR_ACCELERATION_LIMIT;
    }

    @Override
    public double getAngularAccelerationLimit() {
        return ANGULAR_ACCELERATION_LIMIT;
    }
}
