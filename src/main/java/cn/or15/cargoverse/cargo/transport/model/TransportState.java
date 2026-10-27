package cn.or15.cargoverse.cargo.transport.model;

import java.util.Map;

/** Immutable per-load state. The previous observation is transient and deliberately not restored. */
public record TransportState(TransportInteriorState interior, boolean pressureReleasing,
                             double effectiveAgeTicks, Map<Factor, Exposure> exposure,
                             long impactSequence, boolean impactSettled, TransportObservation previous) {
    public enum Factor { CONTAINMENT, SEALING, IMPACT, WATER, LIGHT, TEMPERATURE, PRESSURE, AGING,
                         TEMPERATURE_LOWER, TEMPERATURE_UPPER, HUMIDITY, LIGHT_LOWER, TILT }
    public static final TransportState EMPTY = new TransportState(TransportInteriorState.UNKNOWN, false, 0, Map.of(), 0, false, null);
    public TransportState(Double temperature, Double pressure, boolean releasing, double age,
                          Map<Factor, Exposure> exposure, long sequence, boolean settled, TransportObservation previous) {
        this(new TransportInteriorState(temperature, pressure, null, null, TransportInteriorState.Structure.UNKNOWN),
            releasing, age, exposure, sequence, settled, previous);
    }
    public Double internalTemperature() { return interior.temperature(); }
    public Double internalPressure() { return interior.pressure(); }
    public TransportState withStructure(TransportInteriorState.Structure structure) {
        var next = new TransportInteriorState(interior.temperature(), interior.pressure(), interior.humidity(), interior.light(), structure);
        return new TransportState(next, pressureReleasing, effectiveAgeTicks, exposure, impactSequence, impactSettled, previous);
    }
    public TransportState {
        java.util.Objects.requireNonNull(interior);
        TransportProperties.finite(effectiveAgeTicks);
        if (effectiveAgeTicks < 0 || impactSequence < 0 || impactSettled && impactSequence == 0
            || pressureReleasing && interior.pressure() == null) throw new IllegalArgumentException("Invalid transport state");
        exposure = Map.copyOf(exposure);
        if (exposure.containsKey(Factor.IMPACT)) throw new IllegalArgumentException("Impacts use event state, not exposure timers");
    }
    /** Native inventory changes do not reset state. No quantity-weighted rejuvenation. */
    public TransportState afterAppend() { return this; }
    public TransportState afterPartialWithdrawal() { return this; }
    public TransportState paused() {
        return new TransportState(interior.paused(), pressureReleasing, effectiveAgeTicks, exposure, impactSequence, impactSettled, null);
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
