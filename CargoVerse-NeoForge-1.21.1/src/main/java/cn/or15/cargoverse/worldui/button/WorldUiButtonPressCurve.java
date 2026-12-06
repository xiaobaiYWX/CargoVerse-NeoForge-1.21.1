package cn.or15.cargoverse.worldui.button;

/** Pure press-then-release curve shared by overlay and model animation tests. */
public final class WorldUiButtonPressCurve {
    public static double progress(double elapsedSeconds,
                                  WorldUiButtonAnimationSpec animation) {
        if (!Double.isFinite(elapsedSeconds) || elapsedSeconds <= 0.0D) return 0.0D;
        if (elapsedSeconds >= animation.totalSeconds()) return 0.0D;
        double press = animation.pressSeconds();
        if (elapsedSeconds < press) {
            return easeOut(elapsedSeconds / press);
        }
        double releaseElapsed = elapsedSeconds - press;
        if (releaseElapsed >= animation.releaseSeconds()) return 0.0D;
        return 1.0D - easeIn(releaseElapsed / animation.releaseSeconds());
    }

    private static double easeOut(double value) {
        double inverse = 1.0D - clamp(value);
        return 1.0D - inverse * inverse;
    }

    private static double easeIn(double value) {
        double clamped = clamp(value);
        return clamped * clamped;
    }

    private static double clamp(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private WorldUiButtonPressCurve() {
    }
}
