package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;

/** Cargo material properties, independent of medium, container and presentation names. */
public record TransportProperties(LevelLoss containment, LevelLoss sealing, Impact impact,
                                  Loss waterExposure, Light lightExposure, Range temperature,
                                  Range pressure, Aging aging) {
    public static final TransportProperties NONE = new TransportProperties(null, null, null, null, null, null, null, null);
    public static final long MAX_TICKS = 1_000_000_000_000L;
    public TransportProperties {
        if (pressure != null && (pressure.min() != null && pressure.min() < 0
            || pressure.max() != null && pressure.max() < 0)) throw new IllegalArgumentException("Negative pressure boundary");
    }
    public boolean needsTemperature() { return temperature != null || aging != null; }
    public record Loss(long graceTicks, long intervalTicks, int amount) {
        public Loss {
            if (graceTicks < 0 || graceTicks > MAX_TICKS || intervalTicks <= 0 || intervalTicks > MAX_TICKS || amount <= 0)
                throw new IllegalArgumentException("Invalid native loss schedule");
        }
    }
    public record LevelLoss(int requiredLevel, Loss loss) {
        public LevelLoss { level(requiredLevel, 1, 2); java.util.Objects.requireNonNull(loss); }
    }
    public record Impact(double tolerance, int damageAmount) {
        public Impact { positive(tolerance); if (damageAmount <= 0) throw new IllegalArgumentException("Invalid impact damage"); }
    }
    public record Light(int max, Loss loss) {
        public Light { level(max, 0, 14); java.util.Objects.requireNonNull(loss); }
    }
    public record Range(Double min, Double max, Loss loss) {
        public Range {
            if (min == null && max == null) throw new IllegalArgumentException("Empty safety range");
            if (min != null) finite(min);
            if (max != null) finite(max);
            if (min != null && max != null && min > max) throw new IllegalArgumentException("Inverted safety range");
            java.util.Objects.requireNonNull(loss);
        }
        public boolean safe(double value) { return (min == null || value >= min) && (max == null || value <= max); }
    }
    public record Rates(List<Double> breakpoints, List<Double> rates) {
        public Rates {
            breakpoints = List.copyOf(breakpoints); rates = List.copyOf(rates);
            if (breakpoints.size() > 32 || rates.size() != breakpoints.size() + 1)
                throw new IllegalArgumentException("Invalid bounded temperature curve");
            double previous = Double.NEGATIVE_INFINITY;
            for (double point : breakpoints) { finite(point); if (point <= previous) throw new IllegalArgumentException("Unsorted temperature curve"); previous = point; }
            for (double rate : rates) { positive(rate); if (rate > 1_000_000) throw new IllegalArgumentException("Excessive aging rate"); }
        }
        public double at(double temperature) {
            int index = 0;
            while (index < breakpoints.size() && temperature >= breakpoints.get(index)) index++;
            return rates.get(index);
        }
    }
    public record Aging(long budgetTicks, Rates temperatureRates, Loss loss) {
        public Aging {
            if (budgetTicks <= 0 || budgetTicks > MAX_TICKS || loss == null || loss.graceTicks() != 0)
                throw new IllegalArgumentException("Aging uses its budget, not another grace period");
            java.util.Objects.requireNonNull(temperatureRates);
        }
        public Loss schedule() { return new Loss(budgetTicks, loss.intervalTicks(), loss.amount()); }
    }
    static void level(int value, int min, int max) {
        if (value < min || value > max) throw new IllegalArgumentException("Level outside " + min + ".." + max);
    }
    static void finite(double value) {
        if (!Double.isFinite(value) || Math.abs(value) > MAX_TICKS) throw new IllegalArgumentException("Non-finite or excessive transport value");
    }
    static void positive(double value) { finite(value); if (value <= 0) throw new IllegalArgumentException("Expected positive value"); }
}
