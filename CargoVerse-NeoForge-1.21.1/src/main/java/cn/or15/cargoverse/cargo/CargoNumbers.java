package cn.or15.cargoverse.cargo;

/** Shared saturation rules for persisted cargo counts, prices and experience. */
public final class CargoNumbers {
    private CargoNumbers() {
    }

    public static int roundedNonNegativeInt(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE
            : (int)Math.round(value);
    }

    public static int wholeNonNegativeInt(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0;
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE
            : (int)Math.floor(value);
    }

    public static int saturatedAdd(int first, int second) {
        long value = (long)Math.max(0, first) + Math.max(0, second);
        return value >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int)value;
    }
}
