package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.effect.animation.SimpleLerpedAnimation;

/** Client-only visual integration for the finite four-turn engagement stroke. */
final class RotaryDockingClientAnimation {
    private static final double TICKS_PER_MINUTE = 20.0D * 60.0D;
    private final SimpleLerpedAnimation engagement = SimpleLerpedAnimation.linear(0.0D, 1.0D);

    void tick(float signedRpm) {
        double next = Math.clamp(this.engagement.target()
                + signedRpm / (TICKS_PER_MINUTE * RotaryDockingActuator.DEFAULT_THRESHOLD_TURNS),
            0.0D, 1.0D);
        this.engagement.setTarget(next);
        this.engagement.tick();
    }

    void snapTo(double progress) {
        this.engagement.snapTo(progress);
    }

    float value(float partialTick) {
        return this.engagement.getValue(partialTick);
    }
}
