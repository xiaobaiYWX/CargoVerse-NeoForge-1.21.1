package cn.or15.cargoverse.cargo.transport.model;

import java.util.EnumMap;
import java.util.Map;

/** Transient evaluator output, not a second simulation or a persisted loss ledger. */
public record TransportReport(Map<TransportState.Factor, Reading> readings) {
    public static final TransportReport EMPTY = new TransportReport(Map.of());
    public record Reading(long tick, TransportEvaluator.Risk risk, int lostAmount) {
        public Reading {
            if (tick < 0 || risk == null || lostAmount < 0) throw new IllegalArgumentException("Invalid transport reading");
        }
    }
    public TransportReport { readings = Map.copyOf(readings); }

    /** Environment and motion have independent clocks; neither can overwrite the other channel. */
    public TransportReport update(long tick, TransportEvaluator.Evaluation result, boolean impactOnly) {
        var next = new EnumMap<TransportState.Factor, Reading>(TransportState.Factor.class);
        next.putAll(readings);
        result.risks().forEach((factor, risk) -> {
            if ((factor == TransportState.Factor.IMPACT) == impactOnly)
                next.put(factor, new Reading(tick, risk, result.losses().getOrDefault(factor, 0)));
        });
        return new TransportReport(next);
    }

    public Reading current(TransportState.Factor factor, long tick) {
        var value = readings.get(factor);
        long lifetime = factor == TransportState.Factor.IMPACT ? TransportImpactSampler.SAMPLE_INTERVAL_TICKS : TransportObservation.MAX_WINDOW_TICKS;
        return value != null && tick >= value.tick() && tick - value.tick() <= lifetime ? value : null;
    }
}
