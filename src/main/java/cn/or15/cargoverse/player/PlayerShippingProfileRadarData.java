package cn.or15.cargoverse.player;

/** Normalized five-axis values used by the shipping profile radar chart. */
public record PlayerShippingProfileRadarData(
    boolean available,
    double loadScale,
    double cargoValue,
    double richness,
    double coverage,
    double reliability
) {
    public static final PlayerShippingProfileRadarData EMPTY =
        new PlayerShippingProfileRadarData(false, 0.0D, 0.0D, 0.0D,
            0.0D, 0.0D);

    public PlayerShippingProfileRadarData {
        loadScale = clamp(loadScale);
        cargoValue = clamp(cargoValue);
        richness = clamp(richness);
        coverage = clamp(coverage);
        reliability = clamp(reliability);
    }

    public double value(int axis) {
        return switch (axis) {
            case 0 -> loadScale;
            case 1 -> cargoValue;
            case 2 -> richness;
            case 3 -> coverage;
            case 4 -> reliability;
            default -> throw new IndexOutOfBoundsException(axis);
        };
    }

    private static double clamp(double value) {
        return Double.isFinite(value)
            ? Math.max(0.0D, Math.min(1.0D, value)) : 0.0D;
    }
}
