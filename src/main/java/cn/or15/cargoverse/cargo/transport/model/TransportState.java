package cn.or15.cargoverse.cargo.transport.model;

import java.util.Map;

/** Immutable per-load state. The previous observation is transient and deliberately not restored. */
public record TransportState(Double internalTemperature, Double internalPressure, boolean pressureReleasing,
                             double effectiveAgeTicks, Map<Factor, Exposure> exposure,
                             long impactSequence, boolean impactSettled, TransportObservation previous) {
    public enum Factor { CONTAINMENT, SEALING, IMPACT, WATER, LIGHT, TEMPERATURE, PRESSURE, AGING }
    public static final TransportState EMPTY = new TransportState(null, null, false, 0, Map.of(), 0, false, null);
    public TransportState {
        if (internalTemperature != null) TransportProperties.finite(internalTemperature);
        if (internalPressure != null) { TransportProperties.finite(internalPressure); if (internalPressure < 0) throw new IllegalArgumentException("Negative internal pressure"); }
        TransportProperties.finite(effectiveAgeTicks);
        if (effectiveAgeTicks < 0 || impactSequence < 0 || impactSettled && impactSequence == 0
            || pressureReleasing && internalPressure == null) throw new IllegalArgumentException("Invalid transport state");
        exposure = Map.copyOf(exposure);
        if (exposure.containsKey(Factor.IMPACT)) throw new IllegalArgumentException("Impacts use event state, not exposure timers");
    }
    /** Native inventory changes do not reset state. No quantity-weighted rejuvenation. */
    public TransportState afterAppend() { return this; }
    public TransportState afterPartialWithdrawal() { return this; }
    public TransportState paused() {
        return new TransportState(internalTemperature, internalPressure, pressureReleasing, effectiveAgeTicks, exposure, impactSequence, impactSettled, null);
    }
    public record Exposure(double graceRemaining, double remainderTicks) {
        public Exposure {
            TransportProperties.finite(graceRemaining); TransportProperties.finite(remainderTicks);
            if (graceRemaining < 0 || remainderTicks < 0 || graceRemaining > 0 && remainderTicks > 0)
                throw new IllegalArgumentException("Invalid exposure remainder");
        }
        public static Exposure start(TransportProperties.Loss loss) { return new Exposure(loss.graceTicks(), 0); }
        public Advance advance(double ticks, TransportProperties.Loss loss, int nativeAmount) {
            TransportProperties.finite(ticks);
            if (ticks < 0 || nativeAmount < 0 || graceRemaining > loss.graceTicks() || remainderTicks >= loss.intervalTicks())
                throw new IllegalArgumentException("Exposure does not match loss rule");
            double graceUsed = Math.min(graceRemaining, ticks);
            double accrued = remainderTicks + ticks - graceUsed;
            double events = Math.floor(accrued / loss.intervalTicks());
            double remainder = accrued % loss.intervalTicks();
            long eventsToEmpty = (nativeAmount + (long)loss.amount() - 1) / loss.amount();
            int lost = events >= eventsToEmpty ? nativeAmount : (int)((long)events * loss.amount());
            return new Advance(new Exposure(graceRemaining - graceUsed, remainder), lost);
        }
    }
    public record Advance(Exposure exposure, int lost) {}
}
