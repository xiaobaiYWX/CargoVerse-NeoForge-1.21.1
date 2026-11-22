package cn.or15.cargoverse.cargo.transport.model;

import java.util.EnumMap;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

/** Evaluates direct protection, route observations and elapsed exposure without simulating a container climate. */
public final class TransportEvaluator {
    private TransportEvaluator() {}
    public enum Risk { UNKNOWN, PROTECTED, SAFE, GAP, EXPOSED, LOSS }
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
        var interior = new TransportInteriorState(
            observation.brightness() == null ? null : TransportControls.light(rules,settings,observation.brightness()),
            new TransportInteriorState.Structure(null,TransportAbilityResponse.internalTilt(rules,settings,observation.supportTiltDegrees())));
        return new TransportState(interior, 0, Map.of(), 0, false, observation);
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
        // Environment and motion have different clocks; an old endpoint comparison is not a fresh reading.
        w.structure = new TransportInteriorState.Structure(null,TransportAbilityResponse.internalTilt(rules,settings,now.supportTiltDegrees()));
        var caps = rules.capabilities();
        long dt = now.follows(old) ? now.tick() - old.tick() : 0;
        if (p.temperature() != null && p.declarations() == null) {
            var range = p.temperature();
            rule(w,TEMPERATURE,TEMPERATURE,range.loss(),dt,caps.hasVacuumInsulation(),
                old == null || old.climate() == null ? null : !range.safe(old.climate()),
                now.climate() == null ? null : !range.safe(now.climate()));
        } else if (p.temperature() != null) {
            var range = p.temperature();
            var previous = old == null ? null : old.climate();
            if (range.min() != null) rule(w,TEMPERATURE_LOWER,TEMPERATURE,p.temperatureBoundaryLoss(false),dt,
                caps.hasVacuumInsulation(), previous == null ? null : previous < range.min(),
                now.climate() == null ? null : now.climate() < range.min());
            if (range.max() != null) rule(w,TEMPERATURE_UPPER,TEMPERATURE,p.temperatureBoundaryLoss(true),dt,
                caps.hasVacuumInsulation(), previous == null ? null : previous > range.max(),
                now.climate() == null ? null : now.climate() > range.max());
        }
        if (p.aging() != null) {
            if (caps.hasThermalControl()) w.risk(AGING,Risk.PROTECTED);
            else {
                w.age=Math.min(TransportProperties.MAX_TICKS,w.age+dt);
                w.accrue(AGING,AGING,p.aging().schedule(),dt);
                w.risk(AGING,w.age<p.aging().budgetTicks()?Risk.SAFE:Risk.EXPOSED);
            }
        }
        if (p.pressure() != null) {
            boolean altitude = p.pressureUsesAltitude();
            Double current = altitude ? now.worldY() : now.legacyPressure();
            Double previous = old == null ? null : altitude ? old.worldY() : old.legacyPressure();
            rule(w,PRESSURE,PRESSURE,p.pressure().loss(),dt,caps.hasPressureControl(),
                previous == null ? null : !p.pressure().safe(previous), current == null ? null : !p.pressure().safe(current));
        }
        if (p.keepDry() != null) rule(w,HUMIDITY,HUMIDITY,p.keepDry(),dt,caps.hasWaterproofBody(),
            old == null ? null : old.wet(),now.wet());
        if (p.containment() != null) {
            boolean gap = caps.containmentLevel() < p.containment().requiredLevel();
            w.expose(CONTAINMENT,p.containment().loss(),gap ? dt : 0,gap ? Risk.GAP : Risk.PROTECTED);
        }
        if (p.sealing() != null) {
            boolean gap = caps.sealingLevel() < p.sealing().requiredLevel();
            w.expose(SEALING,p.sealing().loss(),gap ? dt : 0,gap ? Risk.GAP : Risk.PROTECTED);
        }
        if (p.waterExposure() != null) rule(w,WATER,WATER,p.waterExposure(),dt,caps.sealingLevel()>0,
            old == null ? null : old.waterContact(),now.waterContact());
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
        return finish(w, now);
    }

    private static void rule(Work work, TransportState.Factor counter, TransportState.Factor report,
                             TransportProperties.Loss loss, long elapsed, boolean protectedByEquipment,
                             Boolean previousViolation, Boolean currentViolation) {
        if (protectedByEquipment) work.risk(report,Risk.PROTECTED);
        else if (currentViolation == null) work.risk(report,Risk.UNKNOWN);
        else {
            work.risk(report,currentViolation ? Risk.EXPOSED : Risk.SAFE);
            if(Boolean.TRUE.equals(previousViolation)) work.accrue(counter,report,loss,elapsed);
        }
    }

    /** Endpoint impact events MUST NOT advance/reset the separate 20-tick environment baseline. */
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
        var next = lost == w.amount ? TransportState.EMPTY : new TransportState(new TransportInteriorState(w.light,w.structure), w.age, w.exposure, w.impactSequence, w.impactSettled, previous);
        return new Evaluation(next, lost, w.risks, actualLosses);
    }

    private static final class Work {
        Integer light;
        TransportInteriorState.Structure structure;
        boolean impactSettled;
        long impactSequence;
        double age;
        final int amount;
        final EnumMap<TransportState.Factor, TransportState.Exposure> exposure = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Risk> risks = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Integer> losses = new EnumMap<>(TransportState.Factor.class);
        Work(TransportState s, int amount) {
            light = s.interior().light(); structure = s.interior().structure();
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
            accrue(counter,report,rule,ticks);
        }
        void accrue(TransportState.Factor counter,TransportState.Factor report,TransportProperties.Loss rule,double ticks) {
            if (ticks <= 0) return; // Safe means pause, not erase a previous remainder.
            var advance = exposure.getOrDefault(counter, TransportState.Exposure.start(rule)).advance(ticks, rule, amount);
            exposure.put(counter, advance.exposure()); loss(report, advance.lost());
        }
    }

}
