package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;

/** Cargo-side conditions and loss schedules, independent of container abilities and presentation names. */
public record TransportProperties(DirectRequirements direct, StateConditions conditions,
                                  TransportTypes.Conditions declarations) {
    public TransportProperties(DirectRequirements direct, StateConditions conditions) { this(direct,conditions,null); }
    public record DirectRequirements(LevelLoss containment, LevelLoss sealing) {
        public DirectRequirements {
            if (containment != null && containment.requiredLevel() == 0) containment = null;
            if (sealing != null && sealing.requiredLevel() == 0) sealing = null;
        }
    }
    /** Compiled cargo conditions. Endpoint-velocity events and tilt exposure are independent. */
    public record StateConditions(Range temperature, Range pressure, Light light, Aging aging,
                                  Loss liquidWaterContact, Impact impact, Loss keepDry, Light minimumLight, Range tilt,
                                  TransportTypes.Bound coldLimit, TransportTypes.Bound heatLimit, Loss frozenExposure, Loss warmExposure) {
        public StateConditions(Range temperature,Range pressure,Light light,Aging aging,Loss water,Impact impact,Loss keepDry,
                               Light minimumLight,Range tilt) {
            this(temperature,pressure,light,aging,water,impact,keepDry,minimumLight,tilt,null,null,null,null);
        }
        public StateConditions(Range temperature, Range pressure, Light light, Aging aging,
                               Loss water, Impact impact) { this(temperature,pressure,light,aging,water,impact,null,null,null); }
        public StateConditions(Range temperature,Range pressure,Light light,Aging aging,Loss water,Impact impact,Loss keepDry,Light minimumLight) {
            this(temperature,pressure,light,aging,water,impact,keepDry,minimumLight,null);
        }
        public StateConditions {
            if (light != null && light.max() == 15) light = null;
            if (minimumLight != null && minimumLight.max() == 0) minimumLight = null;

        }
    }
    public TransportProperties(LevelLoss containment, LevelLoss sealing, Impact impact, Loss waterExposure,
                               Light lightExposure, Range temperature, Range pressure, Aging aging) {
        this(new DirectRequirements(containment, sealing),
            new StateConditions(temperature, pressure, lightExposure, aging, waterExposure, impact));
    }
    public LevelLoss containment() { return direct.containment(); }
    public LevelLoss sealing() { return direct.sealing(); }
    public Impact impact() { return conditions.impact(); }
    public Loss waterExposure() { return conditions.liquidWaterContact(); }
    public Light lightExposure() { return conditions.light(); }
    public Range temperature() { return conditions.temperature(); }
    public Range pressure() { return conditions.pressure(); }
    public Aging aging() { return conditions.aging(); }
    public Loss frozenExposure() { return conditions.frozenExposure(); }
    public Loss warmExposure() { return conditions.warmExposure(); }
    public TransportTypes.Bound coldLimit() { return conditions.coldLimit(); }
    public TransportTypes.Bound heatLimit() { return conditions.heatLimit(); }
    public boolean hasConflictingClimateBounds() {
        return coldLimit()!=null && heatLimit()!=null && coldLimit().value()>heatLimit().value();
    }
    public Loss keepDry() { return conditions.keepDry(); }
    public Light minimumLight() { return conditions.minimumLight(); }
    public Range tilt() { return conditions.tilt(); }
    public static final TransportProperties NONE = new TransportProperties(null, null, null, null, null, null, null, null);
    public static final long MAX_TICKS = 1_000_000_000_000L;
    public TransportProperties {
        java.util.Objects.requireNonNull(direct);
        java.util.Objects.requireNonNull(conditions);
        if (declarations != null) {
            var compiled = TransportConfiguration.compileValues(declarations);
            if (compiled.equals(NONE)) throw new IllegalArgumentException("Inactive conditions must canonicalize to NONE");
            if (!direct.equals(compiled.direct()) || !conditions.equals(compiled.conditions()))
                throw new IllegalArgumentException("Registered conditions and compiled requirements disagree");
        }
    }
    public boolean needsTemperature() { return temperature()!=null || coldLimit()!=null || heatLimit()!=null; }
    public boolean hasThermalCondition() { return needsTemperature() || aging()!=null || frozenExposure()!=null || warmExposure()!=null; }
    public boolean pressureUsesAltitude() {
        return declarations != null && declarations.entries().stream()
            .anyMatch(e -> e.parameters() instanceof TransportTypes.Pressure rule && rule.altitude());
    }
    public record Loss(long graceTicks, long intervalTicks, int amount) {
        public Loss {
            if (graceTicks < 0 || graceTicks > MAX_TICKS || intervalTicks <= 0 || intervalTicks > MAX_TICKS || amount <= 0)
                throw new IllegalArgumentException("Invalid native loss schedule");
        }
    }
    public record LevelLoss(int requiredLevel, Loss loss) {
        public LevelLoss { level(requiredLevel, 0, 2); if (requiredLevel > 0) java.util.Objects.requireNonNull(loss); }
    }
    /** Maximum adjacent-sample velocity-vector change in blocks/game-second, before additive cushioning. */
    public record Impact(double tolerance, int damageAmount) {
        public Impact { positive(tolerance); if (damageAmount <= 0) throw new IllegalArgumentException("Invalid impact damage"); }
    }
    public record Light(int max, Loss loss) {
        public Light { level(max, 0, 15); if (max < 15) java.util.Objects.requireNonNull(loss); }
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
        public static final Rates CONSTANT = new Rates(List.of(), List.of(1.0));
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
