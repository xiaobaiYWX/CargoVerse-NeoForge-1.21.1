package cn.or15.vstrade.blockentity;

import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetPair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;

public class CargoDockingPortPair extends MagnetPair<CargoDockingPortBlockEntity> {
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
        return relativePosition.lengthSquared() < 16.0D && moment1.dot(moment2) < -0.65D;
    }

    @Override
    protected double forceDistanceScale(double distance, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        double scaledDistance = 1.0D + Math.max(0.0D, distance - 0.25D);
        scaledDistance *= scaledDistance;
        scaledDistance *= scaledDistance;
        return 4.0D / scaledDistance;
    }

    @Override
    protected double torqueDistanceScale(double distance, CargoDockingPortBlockEntity first, CargoDockingPortBlockEntity second) {
        double scaledDistance = 1.0D + Math.max(0.0D, distance - 0.5D);
        scaledDistance *= scaledDistance;
        return 1.0D / scaledDistance;
    }

    @Override
    public double getDampingRatio() {
        return 0.8D;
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
