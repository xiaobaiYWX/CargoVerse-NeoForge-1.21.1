package cn.or15.cargoverse.effect.animation;

import net.createmod.catnip.animation.LerpedFloat;

/**
 * Client-side visual value which smoothly follows a logical target.
 * Keep the logical state authoritative; only this derived visual value is ticked locally.
 */
public final class SimpleLerpedAnimation {
    private final LerpedFloat value;
    private SimpleAnimationMode mode;
    private double chaseSpeed;
    private double target;

    public SimpleLerpedAnimation(double initialValue, double chaseSpeed, SimpleAnimationMode mode) {
        this.value = LerpedFloat.linear().startWithValue(initialValue);
        this.target = initialValue;
        configure(chaseSpeed, mode);
        this.value.chase(initialValue, chaseSpeed, mode.chaser());
    }

    public static SimpleLerpedAnimation linear(double initialValue, double unitsPerTick) {
        return new SimpleLerpedAnimation(initialValue, unitsPerTick, SimpleAnimationMode.LINEAR);
    }

    public static SimpleLerpedAnimation exponential(double initialValue, double smoothing) {
        return new SimpleLerpedAnimation(initialValue, smoothing, SimpleAnimationMode.EXPONENTIAL);
    }

    public SimpleLerpedAnimation configure(double chaseSpeed, SimpleAnimationMode mode) {
        if (!Double.isFinite(chaseSpeed) || chaseSpeed < 0.0D) {
            throw new IllegalArgumentException("chaseSpeed must be finite and non-negative");
        }
        this.chaseSpeed = chaseSpeed;
        this.mode = java.util.Objects.requireNonNull(mode, "mode");
        return this;
    }

    public void setTarget(double target) {
        if (!Double.isFinite(target)) throw new IllegalArgumentException("target must be finite");
        this.target = target;
        this.value.chase(target, chaseSpeed, mode.chaser());
    }

    /** Immediately aligns both interpolation endpoints, e.g. after initial network sync. */
    public void snapTo(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("value must be finite");
        this.target = value;
        this.value.startWithValue(value);
        this.value.chase(value, chaseSpeed, mode.chaser());
    }

    public void tick() {
        this.value.tickChaser();
    }

    public float getValue(float partialTick) {
        return this.value.getValue(partialTick);
    }

    public float getValue() {
        return this.value.getValue();
    }

    public double target() {
        return target;
    }
}
