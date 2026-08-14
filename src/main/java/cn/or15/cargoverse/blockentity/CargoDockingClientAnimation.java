package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.effect.animation.SimpleLerpedAnimation;

/** Client-only interpolation through the three poses authored for the connector. */
final class CargoDockingClientAnimation {
    static final double SEARCHING_OFFSET = 14.0D / 16.0D;
    static final double CONNECTED_OFFSET = 5.0D / 16.0D;
    static final double DEGREES_PER_POSE = 90.0D;
    private static final double POSE_UNITS_PER_TICK = 1.0D / 14.0D;

    private final SimpleLerpedAnimation pose =
        SimpleLerpedAnimation.linear(0.0D, POSE_UNITS_PER_TICK);
    private boolean initialized;

    void tick(CargoDockingConnectorBlock.ConnectorState state) {
        double target = targetPose(state);
        if (!this.initialized) {
            this.pose.snapTo(target);
            this.initialized = true;
        } else {
            this.pose.setTarget(target);
        }
        this.pose.tick();
    }

    float lockOffset(float partialTick) {
        return (float) lockOffsetAt(this.pose.getValue(partialTick));
    }

    float handleAngle(float partialTick) {
        return (float) handleAngleAt(this.pose.getValue(partialTick));
    }

    static double targetPose(CargoDockingConnectorBlock.ConnectorState state) {
        return switch (state) {
            case OFF -> 0.0D;
            case SEARCHING -> 1.0D;
            case CONNECTED -> 2.0D;
        };
    }

    static double lockOffsetAt(double pose) {
        double clamped = Math.max(0.0D, Math.min(2.0D, pose));
        if (clamped <= 1.0D) return SEARCHING_OFFSET * clamped;
        return SEARCHING_OFFSET + (CONNECTED_OFFSET - SEARCHING_OFFSET) * (clamped - 1.0D);
    }

    static double handleAngleAt(double pose) {
        return Math.max(0.0D, Math.min(2.0D, pose)) * DEGREES_PER_POSE;
    }
}
