package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.effect.animation.SimpleLerpedAnimation;

/** Client interpolation for the four passive-port grapples. */
final class CargoDockingPortClientAnimation {
    static final double READY_ANGLE = 15.0D;
    private static final double PROGRESS_PER_TICK = 1.0D / 12.0D;

    private final SimpleLerpedAnimation openness =
        SimpleLerpedAnimation.linear(0.0D, PROGRESS_PER_TICK);
    private boolean initialized;

    void tick(CargoDockingPortVisualState state) {
        double target = targetOpenness(state);
        if (!this.initialized) {
            // A direct short-range capture may arrive as CLOSING without the client
            // ever observing READY. Start it open so the alignment close is visible.
            this.openness.snapTo(state == CargoDockingPortVisualState.CLOSING ? 1.0D : target);
            this.initialized = true;
        }
        this.openness.setTarget(target);
        this.openness.tick();
    }

    float angle(float partialTick) {
        return (float) (this.openness.getValue(partialTick) * READY_ANGLE);
    }

    static double targetOpenness(CargoDockingPortVisualState state) {
        return state == CargoDockingPortVisualState.READY ? 1.0D : 0.0D;
    }
}
