package cn.or15.cargoverse.cargo.transport.model;

import java.util.EnumMap;
import java.util.Map;
import static cn.or15.cargoverse.cargo.transport.model.TransportState.Factor.*;

/** Evaluates direct protection and route requirements without simulating a container climate. */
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
            TransportAbilityResponse.internalTilt(rules,settings,observation.supportTiltDegrees()));
        return new TransportState(interior, 0, Map.of(), 0, false, observation);
    }

    /** A violation advances its timer only across two consecutive samples that fail the requirement. */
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
        w.tiltDegrees = TransportAbilityResponse.internalTilt(rules,settings,now.supportTiltDegrees());
        var caps = rules.capabilities();
        long dt = now.follows(old) ? now.tick() - old.tick() : 0;
        Double previousClimate=old==null?null:old.climate();
        Double currentClimate=now.climate();
        if (p.temperature()!=null) {
            var range=p.temperature();
            rule(w,TEMPERATURE,range.loss(),dt,caps.hasVacuumInsulation(),
                previousClimate==null?null:!range.safe(previousClimate),currentClimate==null?null:!range.safe(currentClimate));
        }
        if (p.coldLimit()!=null) {
            var limit=p.coldLimit();
            rule(w,TEMPERATURE_LOWER,limit.loss(),dt,caps.hasVacuumInsulation(),
                previousClimate==null?null:previousClimate<limit.value(),currentClimate==null?null:currentClimate<limit.value());
        }
        if (p.heatLimit()!=null) {
            var limit=p.heatLimit();
            rule(w,TEMPERATURE_UPPER,limit.loss(),dt,caps.hasVacuumInsulation(),
                previousClimate==null?null:previousClimate>limit.value(),currentClimate==null?null:currentClimate>limit.value());
        }
        if (p.aging()!=null) {
            boolean protectedByEquipment=caps.hasThermalControl();
            if (!protectedByEquipment) w.age=Math.min(TransportProperties.MAX_TICKS,w.age+dt);
            timed(w,p.aging(),dt,protectedByEquipment);
        }
        equipmentRule(w,FROZEN_EXPOSURE,p.frozenExposure(),dt,caps.hasThermalControl(),Risk.EXPOSED);
        equipmentRule(w,WARM_EXPOSURE,p.warmExposure(),dt,caps.hasThermalControl(),Risk.EXPOSED);
        if (p.pressure() != null) {
            boolean altitude = p.pressureUsesAltitude();
            Double current = altitude ? now.worldY() : now.legacyPressure();
            Double previous = old == null ? null : altitude ? old.worldY() : old.legacyPressure();
            rule(w,PRESSURE,p.pressure().loss(),dt,caps.hasPressureControl(),
                previous == null ? null : !p.pressure().safe(previous), current == null ? null : !p.pressure().safe(current));
        }
        if (p.keepDry() != null) rule(w,HUMIDITY,p.keepDry(),dt,caps.hasWaterproofBody(),
            old == null ? null : old.wet(),now.wet());
        if (p.containment() != null) {
            equipmentRule(w,CONTAINMENT,p.containment().loss(),dt,caps.containmentLevel()>=p.containment().requiredLevel(),Risk.GAP);
        }
        if (p.sealing() != null) {
            equipmentRule(w,SEALING,p.sealing().loss(),dt,caps.sealingLevel()>=p.sealing().requiredLevel(),Risk.GAP);
        }
        if (p.waterExposure() != null) rule(w,WATER,p.waterExposure(),dt,caps.sealingLevel()>0,
            old == null ? null : old.waterContact(),now.waterContact());
        w.light = now.brightness() == null ? null
            : TransportControls.light(rules,settings,now.brightness());
        if(p.lightExposure()!=null || p.minimumLight()!=null) {
            Integer previousLight=state.interior().light();
            if(p.lightExposure()!=null) {
                int max=p.lightExposure().max();
                rule(w,LIGHT,p.lightExposure().loss(),dt,false,
                    previousLight==null?null:previousLight>max,w.light==null?null:w.light>max);
            }
            if(p.minimumLight()!=null) {
                int min=p.minimumLight().max();
                rule(w,LIGHT_LOWER,p.minimumLight().loss(),dt,false,
                    previousLight==null?null:previousLight<min,w.light==null?null:w.light<min);
            }
        }
        if(p.tilt()!=null) {
            Double tilt=state.interior().tiltDegrees();
            Double currentTilt=w.tiltDegrees;
            rule(w,TILT,p.tilt().loss(),dt,false,tilt==null?null:!p.tilt().safe(tilt),
                currentTilt==null?null:!p.tilt().safe(currentTilt));
        }
        if (p.conditions().impact() != null) {
            if (dt == 0 || now.impact() == null) w.risk(IMPACT, Risk.UNKNOWN);
            else impact(rules, w, now.impact());
        }
        return finish(w, now);
    }

    private static void equipmentRule(Work work, TransportState.Factor factor, TransportProperties.Loss loss,
                                      long elapsed, boolean protectedByEquipment, Risk unmet) {
        if (loss==null) return;
        if (protectedByEquipment) work.requirementMet(factor,Risk.PROTECTED);
        else {
            work.risk(factor,unmet);
            work.accrue(factor,loss,elapsed);
        }
    }

    private static void timed(Work work, TransportProperties.Aging aging, long elapsed, boolean protectedByEquipment) {
        if (protectedByEquipment) {
            work.risk(AGING,Risk.PROTECTED);
            return;
        }
        work.accrue(AGING,aging.schedule(),elapsed);
        work.risk(AGING,work.age<aging.budgetTicks()?Risk.SAFE:Risk.EXPOSED);
    }

    private static void rule(Work work, TransportState.Factor factor,
                             TransportProperties.Loss loss, long elapsed, boolean protectedByEquipment,
                             Boolean previousViolation, Boolean currentViolation) {
        if (protectedByEquipment) work.requirementMet(factor,Risk.PROTECTED);
        else if (currentViolation == null) work.risk(factor,Risk.UNKNOWN);
        else if (!currentViolation) work.requirementMet(factor,Risk.SAFE);
        else {
            work.risk(factor,Risk.EXPOSED);
            if(Boolean.TRUE.equals(previousViolation)) work.accrue(factor,loss,elapsed);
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
        // Sum independently calculated losses, with actual deductions capped at the remaining amount.
        Map<TransportState.Factor, Integer> actualLosses = new EnumMap<>(TransportState.Factor.class);
        int lost = 0;
        for (var factor : TransportState.Factor.values()) {
            int actual = Math.min(w.amount - lost, w.losses.getOrDefault(factor, 0));
            if (actual > 0) { actualLosses.put(factor, actual); lost += actual; }
            else if (w.risks.get(factor) == Risk.LOSS) w.risks.put(factor, Risk.EXPOSED);
        }
        var next = lost == w.amount ? TransportState.EMPTY : new TransportState(new TransportInteriorState(w.light,w.tiltDegrees), w.age, w.violationTimers, w.impactSequence, w.impactSettled, previous);
        return new Evaluation(next, lost, w.risks, actualLosses);
    }

    private static final class Work {
        Integer light;
        Double tiltDegrees;
        boolean impactSettled;
        long impactSequence;
        double age;
        final int amount;
        final EnumMap<TransportState.Factor, TransportState.ViolationTimer> violationTimers = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Risk> risks = new EnumMap<>(TransportState.Factor.class);
        final EnumMap<TransportState.Factor, Integer> losses = new EnumMap<>(TransportState.Factor.class);
        Work(TransportState s, int amount) {
            light = s.interior().light(); tiltDegrees = s.interior().tiltDegrees();
            age = s.effectiveAgeTicks(); impactSequence = s.impactSequence(); impactSettled = s.impactSettled();
            violationTimers.putAll(s.violationTimers()); this.amount = amount;
        }
        void risk(TransportState.Factor f, Risk risk) {
            risks.merge(f, risk, (a, b) -> a.ordinal() >= b.ordinal() ? a : b);
        }
        void loss(TransportState.Factor f, int lost) {
            if (lost > 0) { losses.merge(f, Math.min(amount, lost), (a, b) -> (int)Math.min(amount, (long)a + b)); risk(f, Risk.LOSS); }
        }
        void requirementMet(TransportState.Factor factor, Risk status) {
            violationTimers.remove(factor);
            risk(factor,status);
        }
        void accrue(TransportState.Factor factor,TransportProperties.Loss rule,double ticks) {
            if (ticks <= 0) return;
            var advance = violationTimers.getOrDefault(factor, TransportState.ViolationTimer.start(rule)).advance(ticks, rule, amount);
            violationTimers.put(factor, advance.timer()); loss(factor, advance.lost());
        }
    }

}
