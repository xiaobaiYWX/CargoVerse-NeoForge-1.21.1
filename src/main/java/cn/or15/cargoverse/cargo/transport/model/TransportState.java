package cn.or15.cargoverse.cargo.transport.model;

import java.util.Map;

/** Immutable per-load state. The previous observation is transient and deliberately not restored. */
public record TransportState(TransportInteriorState interior,
                             double effectiveAgeTicks, Map<Factor, ViolationTimer> violationTimers,
                             long impactSequence, boolean impactSettled, TransportObservation previous) {
    public enum Factor { CONTAINMENT, SEALING, IMPACT, WATER, LIGHT, TEMPERATURE, PRESSURE, AGING,
                         TEMPERATURE_LOWER, TEMPERATURE_UPPER, HUMIDITY, LIGHT_LOWER, TILT, FROZEN_EXPOSURE, WARM_EXPOSURE }
    public static final TransportState EMPTY = new TransportState(TransportInteriorState.UNKNOWN, 0, Map.of(), 0, false, null);
    public TransportState {
        java.util.Objects.requireNonNull(interior);
        TransportProperties.finite(effectiveAgeTicks);
        if (effectiveAgeTicks < 0 || impactSequence < 0 || impactSettled && impactSequence == 0) throw new IllegalArgumentException("Invalid transport state");
        violationTimers = Map.copyOf(violationTimers);
        if (violationTimers.containsKey(Factor.IMPACT)) throw new IllegalArgumentException("Impacts use event state, not violation timers");
    }
    /** Native inventory changes do not reset state. No quantity-weighted rejuvenation. */
    public TransportState afterAppend() { return this; }
    public TransportState afterPartialWithdrawal() { return this; }
    public TransportState paused() {
        return new TransportState(TransportInteriorState.UNKNOWN, effectiveAgeTicks, violationTimers, impactSequence, impactSettled, null);
    }
    /** Timing for the current violation. A confirmed compliant reading discards this timer. */
    public record ViolationTimer(double graceRemaining, double remainderTicks) {
        public ViolationTimer {
            TransportProperties.finite(graceRemaining); TransportProperties.finite(remainderTicks);
            if (graceRemaining < 0 || remainderTicks < 0 || graceRemaining > 0 && remainderTicks > 0)
                throw new IllegalArgumentException("Invalid violation timer remainder");
        }
        public static ViolationTimer start(TransportProperties.Loss loss) { return new ViolationTimer(loss.graceTicks(), 0); }
        public Advance advance(double ticks, TransportProperties.Loss loss, int nativeAmount) {
            TransportProperties.finite(ticks);
            if (ticks < 0 || nativeAmount < 0 || graceRemaining > loss.graceTicks() || remainderTicks >= loss.intervalTicks())
                throw new IllegalArgumentException("ViolationTimer does not match loss rule");
            double graceUsed = Math.min(graceRemaining, ticks);
            double accrued = remainderTicks + ticks - graceUsed;
            double events = Math.floor(accrued / loss.intervalTicks());
            double remainder = accrued % loss.intervalTicks();
            long eventsToEmpty = (nativeAmount + (long)loss.amount() - 1) / loss.amount();
            int lost = events >= eventsToEmpty ? nativeAmount : (int)((long)events * loss.amount());
            return new Advance(new ViolationTimer(graceRemaining - graceUsed, remainder), lost);
        }
    }
    public record Advance(ViolationTimer timer, int lost) {}
}
