package cn.or15.vstrade.cargo;

import java.util.Locale;

public final class CargoMassFormatter {
    private CargoMassFormatter() {
    }

    public static String format(double mass) {
        double safeMass = Math.max(0.0D, mass);
        if (Math.abs(safeMass - Math.rint(safeMass)) < 0.0001D) {
            return String.format(Locale.ROOT, "%.0f pk", safeMass);
        }
        return String.format(Locale.ROOT, "%.2f pk", safeMass);
    }
}
