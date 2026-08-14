package cn.or15.cargoverse.effect.animation;

import net.createmod.catnip.animation.LerpedFloat;

/** The two lightweight chase modes used by Create and Aeronautics. */
public enum SimpleAnimationMode {
    LINEAR(LerpedFloat.Chaser.LINEAR),
    EXPONENTIAL(LerpedFloat.Chaser.EXP);

    private final LerpedFloat.Chaser chaser;

    SimpleAnimationMode(LerpedFloat.Chaser chaser) {
        this.chaser = chaser;
    }

    LerpedFloat.Chaser chaser() {
        return chaser;
    }
}
