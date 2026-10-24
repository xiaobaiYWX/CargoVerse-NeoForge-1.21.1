package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import java.util.Map;

/** Immutable, serializable conversion values. V0 is a test scale, not an in-world calibration claim. */
public record TransportCalibration(String version, List<Double> impactTransmission, List<Double> thermalTauTicks,
                                   List<Double> thermalSpeedPerSecond, List<Integer> lightReduction,
                                   List<Double> maxPressureDifference, double pressureReleaseTauTicks,
                                   double resealRatio, Environment environment, Impulse impulse) {
    public static final TransportCalibration V0 = new TransportCalibration("candidate_v0",
        List.of(1.0, .7, .4, .2), List.of(1200.0, 2400.0, 4800.0, 9600.0),
        List.of(0.0, .1, .3, .6), List.of(0, 5, 10, 15), List.of(0.0, .2, .5, 1.0),
        100, .8, new Environment(20, 20, -.5, 2, 10, 5, 100), new Impulse(1, 20, .2, .1, 3));
    public TransportCalibration {
        if (version == null || version.isBlank()) throw new IllegalArgumentException("Calibration version required");
        impactTransmission = List.copyOf(impactTransmission); thermalTauTicks = List.copyOf(thermalTauTicks);
        thermalSpeedPerSecond = List.copyOf(thermalSpeedPerSecond); lightReduction = List.copyOf(lightReduction);
        maxPressureDifference = List.copyOf(maxPressureDifference);
        for (List<?> table : List.of(impactTransmission, thermalTauTicks, thermalSpeedPerSecond, lightReduction, maxPressureDifference))
            if (table.size() != 4) throw new IllegalArgumentException("Four capability levels required");
        for (int i = 0; i < 4; i++) {
            double ratio = impactTransmission.get(i), tau = thermalTauTicks.get(i), speed = thermalSpeedPerSecond.get(i), pressure = maxPressureDifference.get(i);
            TransportProperties.finite(ratio); TransportProperties.positive(tau); TransportProperties.finite(speed); TransportProperties.finite(pressure);
            if (ratio <= 0 || ratio > 1 || speed < 0 || speed > 1_000_000 || pressure < 0
                || i > 0 && (speed == 0 || pressure == 0) || lightReduction.get(i) < 0 || lightReduction.get(i) > 15)
                throw new IllegalArgumentException("Invalid capability conversion");
            if (i > 0 && (ratio > impactTransmission.get(i - 1) || tau < thermalTauTicks.get(i - 1)
                || speed < thermalSpeedPerSecond.get(i - 1) || pressure < maxPressureDifference.get(i - 1)
                || lightReduction.get(i) < lightReduction.get(i - 1))) throw new IllegalArgumentException("Non-monotone capability conversion");
        }
        if (impactTransmission.getFirst() != 1 || thermalSpeedPerSecond.getFirst() != 0
            || lightReduction.getFirst() != 0 || maxPressureDifference.getFirst() != 0)
            throw new IllegalArgumentException("Level-zero semantics changed");
        TransportProperties.positive(pressureReleaseTauTicks); TransportProperties.positive(resealRatio);
        if (resealRatio >= 1) throw new IllegalArgumentException("Reseal requires hysteresis");
        java.util.Objects.requireNonNull(environment); java.util.Objects.requireNonNull(impulse);
    }
    public record Environment(double base, double biomeScale, double biomeMin, double biomeMax,
                              double solarGain, double rainCooling, double contactHeat, Map<String, Double> dimensionBases) {
        public Environment(double base, double biomeScale, double biomeMin, double biomeMax, double solarGain, double rainCooling, double contactHeat) {
            this(base, biomeScale, biomeMin, biomeMax, solarGain, rainCooling, contactHeat, Map.of());
        }
        public Environment {
            for (double x : new double[]{base, biomeScale, biomeMin, biomeMax, solarGain, rainCooling, contactHeat}) TransportProperties.finite(x);
            if (biomeMin > biomeMax || biomeScale < 0 || solarGain < 0 || rainCooling < 0) throw new IllegalArgumentException("Invalid TU calibration");
            dimensionBases = Map.copyOf(dimensionBases);
            for (var entry : dimensionBases.entrySet()) {
                if (!entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("Invalid dimension calibration ID");
                TransportProperties.finite(entry.getValue());
            }
        }
        /** Already-observed inputs; no dimension-name guessing, light-as-fire or world access here. */
        public double temperature(double biome, int effectiveSkyLight, boolean rain, boolean water, boolean fire, Double dimensionBase) {
            TransportProperties.finite(biome); TransportProperties.level(effectiveSkyLight, 0, 15);
            if (dimensionBase != null) TransportProperties.finite(dimensionBase);
            double localBase = dimensionBase != null ? dimensionBase : base + biomeScale * Math.clamp(biome, biomeMin, biomeMax);
            return fire ? contactHeat : water ? localBase : localBase + solarGain * effectiveSkyLight / 15.0 - (rain ? rainCooling : 0);
        }
    }
    public record Impulse(double noise, double reference, double start, double end, int quietTicks) {
        public Impulse {
            TransportProperties.finite(noise); TransportProperties.positive(reference); TransportProperties.positive(start); TransportProperties.finite(end);
            if (noise < 0 || end < 0 || end >= start || quietTicks < 1 || quietTicks > 100) throw new IllegalArgumentException("Invalid impulse calibration");
        }
    }
}
