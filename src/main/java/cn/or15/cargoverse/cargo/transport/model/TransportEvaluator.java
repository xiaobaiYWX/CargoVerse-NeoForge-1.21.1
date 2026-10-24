package cn.or15.cargoverse.cargo.transport.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.Mode.*;

/** CPU-only transport evaluator. No world, registry, inventory, packet or affix-handler side effects. */
public final class TransportEvaluator {
    private TransportEvaluator() {}
    public enum Risk { SAFE, GAP, EXPOSED, LOSS, UNKNOWN }
    public record Evaluation(TransportState state, int lostAmount, Map<TransportState.Factor, Risk> risks,
                             Map<TransportState.Factor, Integer> losses) {
        public Evaluation { risks = Map.copyOf(risks); losses = Map.copyOf(losses); }
    }

    /** Called only after the eventual transaction has validated a positive first transfer. */
    public static TransportState initialize(TransportSnapshot rules, TransportObservation observation) {
        if (rules.properties().needsTemperature() && observation.temperature() == null
            || rules.needsPressure() && observation.pressure() == null)
            throw new IllegalArgumentException("Necessary initial transport observation is unknown");
        return new TransportState(rules.properties().needsTemperature() ? observation.temperature() : null,
            rules.needsPressure() ? observation.pressure() : null, false, 0, Map.of(), 0, false, observation);
    }

    /** Uses the left endpoint only when both observations are valid and continuous for that factor. */
    public static Evaluation observe(TransportSnapshot rules, TransportCapabilities.Settings settings,
                                     TransportState state, TransportObservation now, int nativeAmount) {
        if (nativeAmount < 0) throw new IllegalArgumentException("Negative native amount");
        rules.validate(settings);
        if (nativeAmount == 0) return new Evaluation(TransportState.EMPTY, 0, Map.of(), Map.of());
        TransportObservation old = state.previous();
        if (old != null && now.tick() < old.tick()) throw new IllegalArgumentException("Transport time went backwards");
        if (old != null && now.tick() == old.tick()) return new Evaluation(state, 0, Map.of(), Map.of());
        Work w = new Work(state, nativeAmount);
        TransportProperties p = rules.properties();
        TransportCapabilities c = rules.capabilities();
        TransportCalibration k = rules.calibration();
        double dt = now.follows(old) ? now.tick() - old.tick() : 0;

        boolean thermal = dt > 0 && old.temperature() != null && now.temperature() != null && w.temperature != null;
        if (p.needsTemperature()) {
            if (!thermal) {
                if (p.temperature() != null) w.risk(TEMPERATURE, Risk.UNKNOWN);
                if (p.aging() != null) w.risk(AGING, Risk.UNKNOWN);
            } else {
                List<ThermalPiece> path = thermalPath(w.temperature, old.temperature(), dt, rules, settings);
                for (ThermalPiece piece : path) {
                    double duration = piece.ticks(), midpoint = piece.midpoint();
                    boolean safe = p.temperature() == null || p.temperature().safe(midpoint);
                    if (p.temperature() != null) w.expose(TEMPERATURE, p.temperature().loss(), safe ? 0 : duration, Risk.SAFE);
                    if (p.aging() != null && safe) {
                        double age = duration * p.aging().temperatureRates().at(midpoint);
                        w.age = Math.min(TransportProperties.MAX_TICKS, w.age + age);
                        w.expose(AGING, p.aging().schedule(), age, Risk.SAFE);
                    } else if (p.aging() != null) w.risk(AGING, Risk.SAFE);
                }
                w.temperature = path.getLast().end();
            }
        }

        boolean pressureKnown = !rules.needsPressure()
            || dt > 0 && old.pressure() != null && now.pressure() != null && w.pressure != null;
        List<PressurePiece> pressurePath = List.of(new PressurePiece(dt, w.pressure == null ? 0 : w.pressure,
            w.pressure == null ? 0 : w.pressure, c.sealingLevel(), false));
        if (rules.needsPressure()) {
            if (!pressureKnown) w.risk(PRESSURE, Risk.UNKNOWN);
            else {
                pressurePath = pressurePath(w.pressure, w.releasing, old.pressure(), dt, c, k);
                for (PressurePiece piece : pressurePath) {
                    if (p.pressure() != null) {
                        double unsafe = unsafePressureTicks(piece, old.pressure(), p.pressure(), k);
                        w.expose(PRESSURE, p.pressure().loss(), unsafe, Risk.SAFE);
                    }
                }
                PressurePiece last = pressurePath.getLast();
                w.pressure = last.end(); w.releasing = last.releasing();
            }
        }

        if (p.containment() != null) {
            boolean gap = c.containmentLevel() < p.containment().requiredLevel();
            if (dt == 0 || old.scatteringMotion() == null || now.scatteringMotion() == null) w.risk(CONTAINMENT, Risk.UNKNOWN);
            else w.expose(CONTAINMENT, p.containment().loss(), gap && old.scatteringMotion() ? dt : 0, gap ? Risk.GAP : Risk.SAFE);
        }
        if (p.sealing() != null) {
            if (dt == 0 || !pressureKnown) w.risk(SEALING, Risk.UNKNOWN);
            else for (PressurePiece piece : pressurePath) {
                boolean gap = piece.effectiveSealing() < p.sealing().requiredLevel();
                w.expose(SEALING, p.sealing().loss(), gap ? piece.ticks() : 0, gap ? Risk.GAP : Risk.SAFE);
            }
        }
        if (p.waterExposure() != null) {
            if (dt == 0 || !pressureKnown || old.waterContact() == null || now.waterContact() == null) w.risk(WATER, Risk.UNKNOWN);
            else for (PressurePiece piece : pressurePath) {
                boolean gap = piece.effectiveSealing() < 1;
                w.expose(WATER, p.waterExposure(), gap && old.waterContact() ? piece.ticks() : 0, gap ? Risk.GAP : Risk.SAFE);
            }
        }
        if (p.lightExposure() != null) {
            if (dt == 0 || old.brightness() == null || now.brightness() == null) w.risk(LIGHT, Risk.UNKNOWN);
            else {
                int light = Math.max(0, old.brightness() - k.lightReduction().get(c.lightBlockingLevel()));
                w.expose(LIGHT, p.lightExposure().loss(), light > p.lightExposure().max() ? dt : 0, Risk.SAFE);
            }
        }
        if (p.impact() != null) {
            if (dt == 0 || now.impact() == null) w.risk(IMPACT, Risk.UNKNOWN);
            else impact(rules, w, now.impact());
        }
        // Resuming/first valid values initialize missing state but never bill the missing window.
        if (p.needsTemperature() && w.temperature == null && now.temperature() != null) w.temperature = now.temperature();
        if (rules.needsPressure() && w.pressure == null && now.pressure() != null) w.pressure = now.pressure();
        return finish(w, now);
    }

    /** Per-tick impact events MUST NOT advance/reset the separate 20-tick environment baseline. */
    public static Evaluation observeImpact(TransportSnapshot rules, TransportState state,
                                           TransportObservation.ImpactEvent event, int nativeAmount) {
        if (nativeAmount < 0) throw new IllegalArgumentException("Negative native amount");
        if (nativeAmount == 0) return new Evaluation(TransportState.EMPTY, 0, Map.of(), Map.of());
        Work w = new Work(state, nativeAmount);
        if (rules.properties().impact() != null) {
            if (event == null) w.risk(IMPACT, Risk.UNKNOWN); else impact(rules, w, event);
        }
        return finish(w, state.previous());
    }
    private static void impact(TransportSnapshot rules, Work w, TransportObservation.ImpactEvent event) {
        if (event.sequence() == 0) w.risk(IMPACT, Risk.SAFE);
        else if (event.sequence() < w.impactSequence) w.risk(IMPACT, Risk.UNKNOWN);
        else {
            if (event.sequence() > w.impactSequence) { w.impactSequence = event.sequence(); w.impactSettled = false; }
            boolean exceeds = event.peak() * rules.calibration().impactTransmission().get(rules.capabilities().cushioningLevel()) > rules.properties().impact().tolerance();
            if (exceeds && !w.impactSettled) { w.loss(IMPACT, rules.properties().impact().damageAmount()); w.impactSettled = true; }
            else w.risk(IMPACT, exceeds ? Risk.EXPOSED : Risk.SAFE);
        }
    }
    private static Evaluation finish(Work w, TransportObservation previous) {
        // Attribute actual losses in fixed factor order; summaries must not claim more damage than existed.
        Map<TransportState.Factor, Integer> actualLosses = new EnumMap<>(TransportState.Factor.class);
        int lost = 0;
        for (var factor : TransportState.Factor.values()) {
            int actual = Math.min(w.amount - lost, w.losses.getOrDefault(factor, 0));
            if (actual > 0) { actualLosses.put(factor, actual); lost += actual; }
            else if (w.risks.get(factor) == Risk.LOSS) w.risks.put(factor, Risk.EXPOSED);
        }
        var next = lost == w.amount ? TransportState.EMPTY : new TransportState(w.temperature, w.pressure,
            w.releasing, w.age, w.exposure, w.impactSequence, w.impactSettled, previous);
        return new Evaluation(next, lost, w.risks, actualLosses);
    }

    private static final class Work {
        Double temperature, pressure;
        boolean releasing, impactSettled;
        long impactSequence;
        double age;
        final int amount;
        final EnumMap<TransportState.Factor, TransportState.Exposure> exposure = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Risk> risks = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Integer> losses = new EnumMap<>(TransportState.Factor.class);
        Work(TransportState s, int amount) {
            temperature = s.internalTemperature(); pressure = s.internalPressure(); releasing = s.pressureReleasing();
            age = s.effectiveAgeTicks(); impactSequence = s.impactSequence(); impactSettled = s.impactSettled();
            exposure.putAll(s.exposure()); this.amount = amount;
        }
        void risk(TransportState.Factor f, Risk risk) {
            risks.merge(f, risk, (a, b) -> a.ordinal() >= b.ordinal() ? a : b);
        }
        void loss(TransportState.Factor f, int lost) {
            if (lost > 0) { losses.merge(f, Math.min(amount, lost), (a, b) -> (int)Math.min(amount, (long)a + b)); risk(f, Risk.LOSS); }
        }
        void expose(TransportState.Factor f, TransportProperties.Loss rule, double ticks, Risk inactive) {
            risk(f, ticks > 0 ? Risk.EXPOSED : inactive);
            if (ticks <= 0) return; // Safe means pause, not erase a previous remainder.
            var advance = exposure.getOrDefault(f, TransportState.Exposure.start(rule)).advance(ticks, rule, amount);
            exposure.put(f, advance.exposure()); loss(f, advance.lost());
        }
    }

    private record ThermalPiece(double ticks, double start, double end, double midpoint) {}
    /** Analytic exponential pieces split at target/safety/aging boundaries, never per elapsed tick. */
    private static List<ThermalPiece> thermalPath(double initial, double outside, double ticks,
                                                 TransportSnapshot rules, TransportCapabilities.Settings settings) {
        double tau = rules.calibration().thermalTauTicks().get(rules.capabilities().insulationLevel());
        double speed = rules.calibration().thermalSpeedPerSecond().get(rules.capabilities().thermalControlLevel()) / 20;
        boolean cool = settings.mode() == COOLING || settings.mode() == AUTOMATIC;
        boolean heat = settings.mode() == HEATING || settings.mode() == AUTOMATIC;
        List<Double> boundaries = new ArrayList<>();
        if (settings.mode() != OFF) boundaries.add(settings.target());
        if (rules.properties().temperature() != null) addBounds(boundaries, rules.properties().temperature());
        if (rules.properties().aging() != null) boundaries.addAll(rules.properties().aging().temperatureRates().breakpoints());
        List<ThermalPiece> pieces = new ArrayList<>();
        double left = ticks, t = initial;
        for (int step = 0; left > 0 && step < boundaries.size() * 2 + 8; step++) {
            double passive = (outside - t) / tau;
            double active = t > settings.target() && cool ? -speed : t < settings.target() && heat ? speed : 0;
            if (t == settings.target()) {
                if (passive > 0 && cool) active = -Math.min(speed, passive);
                else if (passive < 0 && heat) active = Math.min(speed, -passive);
            }
            double equilibrium = outside + active * tau;
            double end = evolve(t, equilibrium, left, tau), duration = left;
            for (double boundary : boundaries) {
                if (boundary > Math.min(t, end) && boundary < Math.max(t, end)) {
                    double crossing = crossing(t, equilibrium, boundary, tau);
                    if (crossing > 0 && crossing < duration) { duration = crossing; end = boundary; }
                }
            }
            pieces.add(new ThermalPiece(duration, t, end, evolve(t, equilibrium, duration / 2, tau)));
            left = Math.max(0, left - duration); t = end;
        }
        if (left > 0) throw new IllegalStateException("Thermal segment bound exceeded");
        return pieces;
    }
    private static void addBounds(List<Double> list, TransportProperties.Range range) {
        if (range.min() != null) list.add(range.min()); if (range.max() != null) list.add(range.max());
    }
    private static double evolve(double start, double equilibrium, double duration, double tau) {
        return start + (equilibrium - start) * -Math.expm1(-duration / tau);
    }
    private static double crossing(double start, double equilibrium, double boundary, double tau) {
        return -tau * Math.log1p((boundary - start) / (start - equilibrium));
    }

    private record PressurePiece(double ticks, double start, double end, int effectiveSealing, boolean releasing) {}
    private static List<PressurePiece> pressurePath(double inside, boolean releasing, double outside, double ticks,
                                                   TransportCapabilities c, TransportCalibration k) {
        if (!c.holdsPressure()) return List.of(new PressurePiece(ticks, outside, outside, c.sealingLevel(), false));
        double max = k.maxPressureDifference().get(c.pressureResistanceLevel());
        double difference = Math.abs(inside - outside);
        boolean open = releasing ? difference > max * k.resealRatio() : difference > max;
        if (!open) return List.of(new PressurePiece(ticks, inside, inside, c.sealingLevel(), false));
        double untilReseal = k.pressureReleaseTauTicks() * Math.log(difference / (max * k.resealRatio()));
        double releaseTicks = Math.min(ticks, untilReseal);
        double end = evolve(inside, outside, releaseTicks, k.pressureReleaseTauTicks());
        boolean stillReleasing = untilReseal > ticks;
        List<PressurePiece> pieces = new ArrayList<>();
        pieces.add(new PressurePiece(releaseTicks, inside, end, 0, stillReleasing));
        if (!stillReleasing && releaseTicks < ticks) pieces.add(new PressurePiece(ticks - releaseTicks, end, end, c.sealingLevel(), false));
        return pieces;
    }
    private static double unsafePressureTicks(PressurePiece piece, double outside, TransportProperties.Range range,
                                              TransportCalibration calibration) {
        if (piece.start() == piece.end()) return range.safe(piece.start()) ? 0 : piece.ticks();
        List<Double> splits = new ArrayList<>(List.of(0.0, piece.ticks()));
        List<Double> bounds = new ArrayList<>(); addBounds(bounds, range);
        for (double b : bounds) if (b > Math.min(piece.start(), piece.end()) && b < Math.max(piece.start(), piece.end()))
            splits.add(crossing(piece.start(), outside, b, calibration.pressureReleaseTauTicks()));
        splits.sort(Double::compare);
        double unsafe = 0;
        for (int i = 1; i < splits.size(); i++) {
            double from = splits.get(i - 1), to = splits.get(i);
            double p = evolve(piece.start(), outside, (from + to) / 2, calibration.pressureReleaseTauTicks());
            if (!range.safe(p)) unsafe += to - from;
        }
        return unsafe;
    }
}
