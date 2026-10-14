package cn.or15.cargoverse.navigation;

/** Stateful per-guide controller. Runtime history is deliberately not persisted. */
public final class NavigationPidController {
    // Derivative filtering is time-based, not an angle/speed ramp or an output slew limit.
    private static final double DERIVATIVE_FILTER_SECONDS = 0.1D;
    private double integral;
    private double previousError;
    private double derivative;
    private boolean initialized;

    public float outputSpeed(float input, boolean hasTarget, double error, double seconds,
                             NavigationPidSettings settings) {
        if (!hasTarget || !Float.isFinite(input) || input == 0 || !Double.isFinite(error)
            || !Double.isFinite(seconds) || seconds <= 0) {
            reset();
            return 0;
        }
        if (Math.abs(error) <= settings.deadZone()) {
            reset();
            // Leaving the dead zone must not differentiate against an old heading.
            return 0;
        }
        if (Math.abs(Math.abs(error) - 180.0D) < 1.0e-7D) {
            reset();
            return Math.copySign(Math.min(Math.abs(input), NavigationGuideOutputSpeed.MAX_RPM), input);
        }
        double outputLimit = Math.min(1.0D, NavigationGuideOutputSpeed.MAX_RPM / (double) Math.abs(input));
        // Re-bound existing history when a changed input speed tightens the actuator limit.
        integral = settings.i() == 0 ? 0 : clamp(integral, -outputLimit / settings.i(), outputLimit / settings.i());
        double rate = initialized ? Math.IEEEremainder(error - previousError, 360.0D) / seconds : 0;
        derivative += seconds / (DERIVATIVE_FILTER_SECONDS + seconds) * (rate - derivative);
        previousError = error;
        initialized = true;
        double nextIntegral = settings.i() == 0 ? 0
            : clamp(integral + error * seconds, -outputLimit / settings.i(), outputLimit / settings.i());
        double proportionalAndDerivative = settings.p() * error + settings.d() * derivative;
        double candidate = proportionalAndDerivative + settings.i() * nextIntegral;
        // Do not integrate further into saturation; opposing error may unwind it.
        if (Math.abs(candidate) <= outputLimit || Math.signum(candidate) != Math.signum(error)) integral = nextIntegral;
        if (settings.i() == 0) integral = 0;
        double demand = clamp(proportionalAndDerivative + settings.i() * integral, -outputLimit, outputLimit);
        return (float) (Math.abs(input) * demand);
    }

    public void reset() {
        integral = previousError = derivative = 0;
        initialized = false;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
