package cn.or15.cargoverse.cargo.transport.model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

/** Direct protection and actual-state conditions propose losses; physical evolution lives in TransportDynamics. */
public final class TransportEvaluator {
    private TransportEvaluator() {}
    public enum Risk { SAFE, GAP, EXPOSED, LOSS, UNKNOWN }
    public record Evaluation(TransportState state, int lostAmount, Map<TransportState.Factor, Risk> risks,
                             Map<TransportState.Factor, Integer> losses) {
        public Evaluation { risks = Map.copyOf(risks); losses = Map.copyOf(losses); }
    }

    /** Called only after the eventual transaction has validated a positive first transfer. */
    public static TransportState initialize(TransportSnapshot rules, TransportObservation observation) {
        return initialize(rules,rules.defaultSettings(),observation);
    }
    public static TransportState initialize(TransportSnapshot rules,TransportCapabilities.Settings settings,TransportObservation observation) {
        rules.validate(settings);
        if (rules.properties().needsTemperature() && observation.temperature() == null
            || rules.needsPressure() && observation.pressure() == null
            || rules.properties().needsHumidity() && observation.humidity()==null)
            throw new IllegalArgumentException("Necessary initial transport observation is unknown");
        var interior = new TransportInteriorState(rules.properties().needsTemperature() ? observation.temperature() : null,
            rules.needsPressure() ? observation.pressure() : null, rules.properties().needsHumidity()?observation.humidity():null,
            observation.brightness() == null ? null : TransportControls.light(rules,settings,observation.brightness()),
            new TransportInteriorState.Structure(null,TransportAbilityResponse.internalTilt(rules,settings,observation.supportTiltDegrees())));
        return new TransportState(interior, false, 0, Map.of(), 0, false, observation);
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
        // Environment and motion have different clocks; an old velocity window is not a fresh reading.
        w.structure = new TransportInteriorState.Structure(null,TransportAbilityResponse.internalTilt(rules,settings,now.supportTiltDegrees()));
        var direct = TransportAbilityResponse.direct(rules.capabilities());
        TransportCalibration k = rules.calibration();
        double dt = now.follows(old) ? now.tick() - old.tick() : 0;

        boolean thermal = dt > 0 && old.temperature() != null && now.temperature() != null && w.temperature != null;
        if (p.needsTemperature()) {
            if (!thermal) {
                if (p.conditions().temperature() != null) w.risk(TEMPERATURE, Risk.UNKNOWN);
                if (p.conditions().aging() != null) w.risk(AGING, Risk.UNKNOWN);
            } else {
                List<TransportDynamics.ThermalPiece> path = TransportDynamics.temperature(w.temperature, old.temperature(), dt, rules, settings);
                for (TransportDynamics.ThermalPiece piece : path) {
                    double duration = piece.ticks(), midpoint = piece.midpoint();
                    boolean safe = p.conditions().temperature() == null || p.conditions().temperature().safe(midpoint);
                    if (p.conditions().temperature() != null) {
                        if (p.declarations()==null) w.expose(TEMPERATURE,p.temperature().loss(),safe?0:duration,Risk.SAFE);
                        else {
                            var range=p.temperature();
                            if(range.min()!=null) w.expose(TEMPERATURE_LOWER,TEMPERATURE,p.temperatureBoundaryLoss(false),midpoint<range.min()?duration:0,Risk.SAFE);
                            if(range.max()!=null) w.expose(TEMPERATURE_UPPER,TEMPERATURE,p.temperatureBoundaryLoss(true),midpoint>range.max()?duration:0,Risk.SAFE);
                        }
                    }
                    if (p.conditions().aging() != null && safe) {
                        double age = duration * p.conditions().aging().temperatureRates().at(midpoint);
                        w.age = Math.min(TransportProperties.MAX_TICKS, w.age + age);
                        w.expose(AGING, p.conditions().aging().schedule(), age, Risk.SAFE);
                    } else if (p.conditions().aging() != null) w.risk(AGING, Risk.SAFE);
                }
                w.temperature = path.getLast().end();
            }
        }

        boolean pressureKnown = !rules.needsPressure()
            || dt > 0 && old.pressure() != null && now.pressure() != null && w.pressure != null;
        List<TransportDynamics.PressurePiece> pressurePath = List.of(new TransportDynamics.PressurePiece(dt, w.pressure == null ? 0 : w.pressure,
            w.pressure == null ? 0 : w.pressure, direct.sealingLevel(), false));
        if (rules.needsPressure()) {
            if (!pressureKnown) w.risk(PRESSURE, Risk.UNKNOWN);
            else {
                pressurePath = TransportDynamics.pressure(w.pressure, w.releasing, old.pressure(), dt,
                    rules, settings);
                for (TransportDynamics.PressurePiece piece : pressurePath) {
                    if (p.conditions().pressure() != null) {
                        double unsafe = TransportDynamics.unsafePressureTicks(piece, p.conditions().pressure());
                        w.expose(PRESSURE, p.conditions().pressure().loss(), unsafe, Risk.SAFE);
                    }
                }
                TransportDynamics.PressurePiece last = pressurePath.getLast();
                w.pressure = last.end(); w.releasing = last.releasing();
                if (p.conditions().pressure() == null) w.risk(PRESSURE, last.releasing() ? Risk.GAP : Risk.SAFE);
            }
        }

        if(p.needsHumidity()) {
            if(dt==0 || !pressureKnown || old.humidity()==null || now.humidity()==null || w.humidity==null) w.risk(HUMIDITY,Risk.UNKNOWN);
            else for(var pressurePiece:pressurePath) {
                var path=TransportDynamics.humidity(w.humidity,old.humidity(),pressurePiece.ticks(),pressurePiece.effectiveSealing(),rules,settings);
                for(var piece:path) w.expose(HUMIDITY,p.humidity().loss(),p.humidity().safe(piece.midpoint())?0:piece.ticks(),Risk.SAFE);
                w.humidity=Math.clamp(path.getLast().end(),0,100);
            }
        }

        if (p.direct().containment() != null) {
            boolean gap = direct.containmentLevel() < p.direct().containment().requiredLevel();
            if (dt == 0 || old.scatteringMotion() == null || now.scatteringMotion() == null) w.risk(CONTAINMENT, Risk.UNKNOWN);
            else w.expose(CONTAINMENT, p.direct().containment().loss(), gap && old.scatteringMotion() ? dt : 0, gap ? Risk.GAP : Risk.SAFE);
        }
        if (p.direct().sealing() != null) {
            if (dt == 0 || !pressureKnown) w.risk(SEALING, Risk.UNKNOWN);
            else for (TransportDynamics.PressurePiece piece : pressurePath) {
                boolean gap = piece.effectiveSealing() < p.direct().sealing().requiredLevel();
                w.expose(SEALING, p.direct().sealing().loss(), gap ? piece.ticks() : 0, gap ? Risk.GAP : Risk.SAFE);
            }
        }
        if (p.conditions().liquidWaterContact() != null) {
            if (dt == 0 || !pressureKnown || old.waterContact() == null || now.waterContact() == null) w.risk(WATER, Risk.UNKNOWN);
            else for (TransportDynamics.PressurePiece piece : pressurePath) {
                boolean gap = piece.effectiveSealing() < 1;
                w.expose(WATER, p.conditions().liquidWaterContact(), gap && old.waterContact() ? piece.ticks() : 0, gap ? Risk.GAP : Risk.SAFE);
            }
        }
        // The saved reading is the current endpoint; integration still uses the continuous left endpoint.
        w.light = now.brightness() == null ? null
            : TransportControls.light(rules,settings,now.brightness());
        if (p.conditions().light() != null || p.minimumLight()!=null) {
            if (dt == 0 || old.brightness() == null || now.brightness() == null) w.risk(LIGHT, Risk.UNKNOWN);
            else {
                int light = TransportControls.light(rules,settings,old.brightness());
                if(p.conditions().light()!=null) w.expose(LIGHT, p.conditions().light().loss(), light > p.conditions().light().max() ? dt : 0, Risk.SAFE);
                if(p.minimumLight()!=null) w.expose(LIGHT_LOWER,LIGHT,p.minimumLight().loss(),light<p.minimumLight().max()?dt:0,Risk.SAFE);
            }
        }
        if(p.tilt()!=null) {
            Double tilt=old==null?null:TransportAbilityResponse.internalTilt(rules,settings,old.supportTiltDegrees());
            if(dt==0 || tilt==null || now.supportTiltDegrees()==null) w.risk(TILT,Risk.UNKNOWN);
            else w.expose(TILT,p.tilt().loss(),p.tilt().safe(tilt)?0:dt,Risk.SAFE);
        }
        if (p.conditions().impact() != null) {
            if (dt == 0 || now.impact() == null) w.risk(IMPACT, Risk.UNKNOWN);
            else impact(rules, w, now.impact());
        }
        // Resuming/first valid values initialize missing state but never bill the missing window.
        if (p.needsTemperature() && w.temperature == null && now.temperature() != null) w.temperature = now.temperature();
        if (rules.needsPressure() && w.pressure == null && now.pressure() != null) w.pressure = now.pressure();
        if (p.needsHumidity() && w.humidity==null && now.humidity()!=null) w.humidity=now.humidity();
        return finish(w, now);
    }

    /** Per-tick impact events MUST NOT advance/reset the separate 20-tick environment baseline. */
    public static Evaluation observeImpact(TransportSnapshot rules, TransportState state,
                                           TransportObservation.ImpactEvent event, int nativeAmount) {
        if (nativeAmount < 0) throw new IllegalArgumentException("Negative native amount");
        if (nativeAmount == 0) return new Evaluation(TransportState.EMPTY, 0, Map.of(), Map.of());
        Work w = new Work(state, nativeAmount);
        if (rules.properties().conditions().impact() != null) {
            if (event == null) w.risk(IMPACT, Risk.UNKNOWN); else impact(rules, w, event);
        }
        return finish(w, state.previous());
    }
    private static void impact(TransportSnapshot rules, Work w, TransportObservation.ImpactEvent event) {
        if (event.sequence() == 0) w.risk(IMPACT, Risk.SAFE);
        else if (event.sequence() < w.impactSequence) w.risk(IMPACT, Risk.UNKNOWN);
        else {
            if (event.sequence() > w.impactSequence) { w.impactSequence = event.sequence(); w.impactSettled = false; }
            boolean exceeds = event.peak() > TransportAbilityResponse.impactTolerance(rules);
            if (exceeds && !w.impactSettled) { w.loss(IMPACT, rules.properties().conditions().impact().damageAmount()); w.impactSettled = true; }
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
        var next = lost == w.amount ? TransportState.EMPTY : new TransportState(new TransportInteriorState(w.temperature, w.pressure, w.humidity, w.light, w.structure),
            w.releasing, w.age, w.exposure, w.impactSequence, w.impactSettled, previous);
        return new Evaluation(next, lost, w.risks, actualLosses);
    }

    private static final class Work {
        Double temperature, pressure, humidity;
        Integer light;
        TransportInteriorState.Structure structure;
        boolean releasing, impactSettled;
        long impactSequence;
        double age;
        final int amount;
        final EnumMap<TransportState.Factor, TransportState.Exposure> exposure = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Risk> risks = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Integer> losses = new EnumMap<>(TransportState.Factor.class);
        Work(TransportState s, int amount) {
            temperature = s.interior().temperature(); pressure = s.interior().pressure(); releasing = s.pressureReleasing();
            humidity = s.interior().humidity(); light = s.interior().light(); structure = s.interior().structure();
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
            expose(f,f,rule,ticks,inactive);
        }
        void expose(TransportState.Factor counter,TransportState.Factor report, TransportProperties.Loss rule,double ticks,Risk inactive) {
            risk(report, ticks > 0 ? Risk.EXPOSED : inactive);
            if (ticks <= 0) return; // Safe means pause, not erase a previous remainder.
            var advance = exposure.getOrDefault(counter, TransportState.Exposure.start(rule)).advance(ticks, rule, amount);
            exposure.put(counter, advance.exposure()); loss(report, advance.lost());
        }
    }

}
