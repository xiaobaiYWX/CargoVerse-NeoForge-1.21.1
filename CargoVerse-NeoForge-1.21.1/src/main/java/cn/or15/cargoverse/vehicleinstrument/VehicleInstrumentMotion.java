package cn.or15.cargoverse.vehicleinstrument;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** Sync precision follows installed displays, not tiny changes in the underlying XYZ vector. */
public final class VehicleInstrumentMotion {
    public static final Vec3 UNAVAILABLE = new Vec3(Double.NaN, Double.NaN, Double.NaN);

    private VehicleInstrumentMotion() {}

    public static boolean shouldSync(Vec3 previous, Vec3 next, List<VehicleInstrumentType> modules) {
        boolean wasAvailable = available(previous);
        boolean isAvailable = available(next);
        if (wasAvailable != isAvailable) return true;
        if (!isAvailable) return false;
        double previousSpeed = previous.horizontalDistance();
        double nextSpeed = next.horizontalDistance();
        for (var type : modules) {
            boolean changed = switch (type) {
                case SPEED_MPS -> speed(previousSpeed, 1) != speed(nextSpeed, 1);
                case SPEED_KPH -> speed(previousSpeed, 3.6D) != speed(nextSpeed, 3.6D);
                case SPEED_KNOTS -> speed(previousSpeed, 3600.0D / 1852.0D) != speed(nextSpeed, 3600.0D / 1852.0D);
                case VERTICAL_SPEED -> vertical(previous.y) != vertical(next.y)
                    || Math.signum(previous.y) != Math.signum(next.y);
                case TRACK_DEVIATION -> (previousSpeed == 0) != (nextSpeed == 0)
                    || nextSpeed != 0 && heading(previous) != heading(next);
                default -> false;
            };
            if (changed) return true;
        }
        return false;
    }

    private static boolean available(Vec3 value) {
        return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private static long speed(double metersPerSecond, double factor) {
        return Math.min(999L, Math.round(metersPerSecond * factor));
    }

    private static long vertical(double value) {
        return Math.min(99L, Math.round(Math.abs(value)));
    }

    private static int heading(Vec3 value) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(value.z, value.x))), 360);
    }
}
