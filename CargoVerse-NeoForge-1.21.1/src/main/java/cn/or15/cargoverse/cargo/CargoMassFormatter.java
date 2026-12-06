package cn.or15.cargoverse.cargo;

import java.util.Locale;

public final class CargoMassFormatter {
    private CargoMassFormatter() {
    }

    public static String format(double mass) {
        double safeMass = Double.isFinite(mass) ? Math.max(0.0D, mass) : 0.0D;
        if (Math.abs(safeMass - Math.rint(safeMass)) < 0.0001D) {
            return String.format(Locale.ROOT, "%.0f Kpg", safeMass);
        }
        return String.format(Locale.ROOT, "%.2f Kpg", safeMass);
    }
}
