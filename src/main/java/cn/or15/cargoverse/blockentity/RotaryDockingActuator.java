package cn.or15.cargoverse.blockentity;

/** Integrates signed Create RPM into a bounded mechanical engagement stroke. */
final class RotaryDockingActuator {
    static final double DEFAULT_THRESHOLD_TURNS = 4.0D;
    private static final double TICKS_PER_MINUTE = 20.0D * 60.0D;

    private final double thresholdTurns;
    private double engagementTurns;

    RotaryDockingActuator() {
        this(DEFAULT_THRESHOLD_TURNS);
    }

    RotaryDockingActuator(double thresholdTurns) {
        if (!(thresholdTurns > 0.0D)) throw new IllegalArgumentException("thresholdTurns must be positive");
        this.thresholdTurns = thresholdTurns;
    }

    void update(float signedRpm) {
        this.engagementTurns = clamp(this.engagementTurns + signedRpm / TICKS_PER_MINUTE,
            0.0D, this.thresholdTurns);
    }

    double progress() {
        return this.engagementTurns / this.thresholdTurns;
    }

    boolean fullyEngaged() {
        return this.engagementTurns >= this.thresholdTurns - 1.0E-9D;
    }

    boolean fullyReleased() {
        return this.engagementTurns <= 1.0E-9D;
    }

    void loadProgress(double progress) {
        this.engagementTurns = clamp(progress, 0.0D, 1.0D) * this.thresholdTurns;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
