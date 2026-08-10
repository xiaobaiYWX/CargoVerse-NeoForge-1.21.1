package cn.or15.cargoverse.trade;

public final class CargoIntegrityReward {
    public static final double FULL_REWARD_THRESHOLD = 0.90D;
    public static final double PERFECT_INTEGRITY_BONUS = 1.10D;
    private static final double PERFECT_EPSILON = 1.0E-6D;

    private CargoIntegrityReward() {
    }

    public static double multiplier(double integrityRatio) {
        if (integrityRatio < 0.0D) {
            return 1.0D;
        }
        double ratio = Math.max(0.0D, Math.min(1.0D, integrityRatio));
        if (ratio >= 1.0D - PERFECT_EPSILON) {
            return PERFECT_INTEGRITY_BONUS;
        }
        if (ratio >= FULL_REWARD_THRESHOLD) {
            return 1.0D;
        }
        return ratio / FULL_REWARD_THRESHOLD;
    }

    public static int apply(int baseAmount, double integrityRatio) {
        return Math.max(0, (int) Math.round(Math.max(0, baseAmount) * multiplier(integrityRatio)));
    }
}
