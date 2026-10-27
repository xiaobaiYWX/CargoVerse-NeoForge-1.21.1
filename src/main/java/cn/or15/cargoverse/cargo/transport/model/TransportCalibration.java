package cn.or15.cargoverse.cargo.transport.model;

import java.util.List;
import java.util.Map;

/** Frozen candidate game parameters. Defaults apply to new loads, never rewrite an active batch. */
public record TransportCalibration(String version, List<Double> velocityChangeBonus, List<Double> thermalTauTicks,
                                   List<Double> thermalSpeedPerSecond, List<Integer> lightReduction,
                                   List<Double> maxPressureDifference, double pressureReleaseTauTicks,
                                   double resealRatio, Environment environment, Motion motion, Exchange exchange) {
    public TransportCalibration(String version,List<Double> impact,List<Double> tau,List<Double> speed,
                                List<Integer> light,List<Double> pressure,double release,double reseal,
                                Environment environment,Motion motion) {
        this(version,impact,tau,speed,light,pressure,release,reseal,environment,motion,Exchange.CANDIDATE);
    }
    public static final TransportCalibration DEFAULT = new TransportCalibration("candidate_short_velocity_window_v1",
        List.of(0.0, 2.0, 5.0, 8.0), List.of(1200.0, 2400.0, 4800.0, 9600.0),
        List.of(0.0, .1, .3, .6), List.of(0, 5, 10, 15), List.of(0.0, .2, .5, 1.0),
        100, .8, new Environment(20, 20, -.5, 2, 10, 100), new Motion(4,5));
    public TransportCalibration {
        if (version == null || version.isBlank()) throw new IllegalArgumentException("Calibration version required");
        velocityChangeBonus = List.copyOf(velocityChangeBonus); thermalTauTicks = List.copyOf(thermalTauTicks);
        thermalSpeedPerSecond = List.copyOf(thermalSpeedPerSecond); lightReduction = List.copyOf(lightReduction);
        maxPressureDifference = List.copyOf(maxPressureDifference);
        for (List<?> table : List.of(velocityChangeBonus, thermalTauTicks, thermalSpeedPerSecond, lightReduction, maxPressureDifference))
            if (table.size() != 4) throw new IllegalArgumentException("Four capability levels required");
        for (int i = 0; i < 4; i++) {
            double bonus = velocityChangeBonus.get(i), tau = thermalTauTicks.get(i), speed = thermalSpeedPerSecond.get(i), pressure = maxPressureDifference.get(i);
            TransportProperties.finite(bonus); TransportProperties.positive(tau); TransportProperties.finite(speed); TransportProperties.finite(pressure);
            if (bonus < 0 || speed < 0 || speed > 1_000_000 || pressure < 0
                || i > 0 && (speed == 0 || pressure == 0) || lightReduction.get(i) < 0 || lightReduction.get(i) > 15)
                throw new IllegalArgumentException("Invalid capability conversion");
            if (i > 0 && (bonus < velocityChangeBonus.get(i - 1) || tau < thermalTauTicks.get(i - 1)
                || speed < thermalSpeedPerSecond.get(i - 1) || pressure < maxPressureDifference.get(i - 1)
                || lightReduction.get(i) < lightReduction.get(i - 1))) throw new IllegalArgumentException("Non-monotone capability conversion");
        }
        if (velocityChangeBonus.getFirst() != 0 || thermalSpeedPerSecond.getFirst() != 0
            || lightReduction.getFirst() != 0 || maxPressureDifference.getFirst() != 0)
            throw new IllegalArgumentException("Level-zero semantics changed");
        TransportProperties.positive(pressureReleaseTauTicks); TransportProperties.positive(resealRatio);
        if (resealRatio >= 1) throw new IllegalArgumentException("Reseal requires hysteresis");
        java.util.Objects.requireNonNull(environment); java.util.Objects.requireNonNull(motion); java.util.Objects.requireNonNull(exchange);
    }
    /** Shared, frozen valve tables: half-lives are NOT exponential time constants. */
    public record Exchange(List<Double> pressureHalfLifeTicks, List<Double> humidityHalfLifeTicks,
                           List<Double> containmentThermalMultipliers) {
        public static final Exchange CANDIDATE = new Exchange(List.of(100.0,300.0,12000.0),
            List.of(600.0,6000.0,24000.0),List.of(1.0,1.25,1.5));
        public Exchange {
            pressureHalfLifeTicks=List.copyOf(pressureHalfLifeTicks); humidityHalfLifeTicks=List.copyOf(humidityHalfLifeTicks);
            containmentThermalMultipliers=List.copyOf(containmentThermalMultipliers);
            for(var table:List.of(pressureHalfLifeTicks,humidityHalfLifeTicks,containmentThermalMultipliers)) {
                if(table.size()!=3) throw new IllegalArgumentException("Three sealing/containment levels required");
                double previous=0;
                for(double value:table) { TransportProperties.positive(value);
                    if(value<previous) throw new IllegalArgumentException("Non-monotone exchange valve"); previous=value; }
            }
            if(containmentThermalMultipliers.getFirst()!=1) throw new IllegalArgumentException("Containment zero must retain baseline heat exchange");
        }
        public double pressureTau(int seal) { return pressureHalfLifeTicks.get(seal)/Math.log(2); }
        public double humidityTau(int seal) { return humidityHalfLifeTicks.get(seal)/Math.log(2); }
    }
    public record Environment(double base, double biomeScale, double biomeMin, double biomeMax,
                              double solarGain, double contactHeat, Map<String, Double> dimensionBases) {
        public Environment(double base, double biomeScale, double biomeMin, double biomeMax, double solarGain, double contactHeat) {
            this(base, biomeScale, biomeMin, biomeMax, solarGain, contactHeat, Map.of());
        }
        public Environment {
            for (double x : new double[]{base, biomeScale, biomeMin, biomeMax, solarGain, contactHeat}) TransportProperties.finite(x);
            if (biomeMin > biomeMax || biomeScale < 0 || solarGain < 0) throw new IllegalArgumentException("Invalid TU calibration");
            dimensionBases = Map.copyOf(dimensionBases);
            for (var entry : dimensionBases.entrySet()) {
                if (!entry.getKey().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("Invalid dimension calibration ID");
                TransportProperties.finite(entry.getValue());
            }
        }
        /** Already-observed inputs; no dimension-name guessing, light-as-fire or world access here. */
        public double temperature(double biome, int effectiveSkyLight, boolean water, boolean fire, Double dimensionBase) {
            TransportProperties.finite(biome); TransportProperties.level(effectiveSkyLight, 0, 15);
            if (dimensionBase != null) TransportProperties.finite(dimensionBase);
            double localBase = dimensionBase != null ? dimensionBase : base + biomeScale * Math.clamp(biome, biomeMin, biomeMax);
            return fire ? contactHeat : water ? localBase : localBase + solarGain * effectiveSkyLight / 15.0;
        }
    }
    public record Motion(int windowTicks, int quietTicks) {
        public Motion {
            if(windowTicks<1 || windowTicks>100 || quietTicks<1 || quietTicks>100)
                throw new IllegalArgumentException("Invalid bounded velocity window");
        }
    }
}
