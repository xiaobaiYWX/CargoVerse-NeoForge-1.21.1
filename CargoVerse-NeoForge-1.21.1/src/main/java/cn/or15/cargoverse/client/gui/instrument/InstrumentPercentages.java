package cn.or15.cargoverse.client.gui.instrument;

/** Shared normalization and discrete-fill rules for percentage instruments. */
final class InstrumentPercentages {
    private InstrumentPercentages() {
    }

    static double normalize(double value) {
        if (Double.isNaN(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    static int percentage(double normalizedValue) {
        return (int) Math.round(normalize(normalizedValue) * 100.0D);
    }

    static int filledSegments(double normalizedValue, int segmentCount) {
        if (segmentCount <= 0) {
            throw new IllegalArgumentException("segmentCount must be positive");
        }
        double normalized = normalize(normalizedValue);
        return normalized == 0.0D ? 0
            : Math.min(segmentCount, (int) Math.ceil(normalized * segmentCount));
    }
}
