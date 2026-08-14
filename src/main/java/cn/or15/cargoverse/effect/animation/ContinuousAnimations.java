package cn.or15.cargoverse.effect.animation;

import net.minecraft.util.Mth;

/** Stateless curves for animations that continuously play while a block is in a state. */
public final class ContinuousAnimations {
    private ContinuousAnimations() {
    }

    public static float rotationDegrees(float renderTicks, float degreesPerTick) {
        return Mth.positiveModulo(renderTicks * degreesPerTick, 360.0F);
    }

    public static float oscillate(float renderTicks, float periodTicks, float amplitude) {
        if (!(periodTicks > 0.0F)) throw new IllegalArgumentException("periodTicks must be positive");
        return Mth.sin(renderTicks / periodTicks * Mth.TWO_PI) * amplitude;
    }

    public static float pulseScale(float renderTicks, float periodTicks, float amplitude) {
        return 1.0F + oscillate(renderTicks, periodTicks, amplitude);
    }
}
