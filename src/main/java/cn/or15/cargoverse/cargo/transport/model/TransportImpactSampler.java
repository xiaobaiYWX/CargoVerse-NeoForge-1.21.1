package cn.or15.cargoverse.cargo.transport.model;

/** Pure adapter for verified world-point velocities in blocks/game-second; does not guess provider units. */
public final class TransportImpactSampler {
    private TransportImpactSampler() {}
    public record Vector(double x, double y, double z) {
        public Vector { TransportProperties.finite(x); TransportProperties.finite(y); TransportProperties.finite(z); }
        public Vector minus(Vector other) { return new Vector(x - other.x, y - other.y, z - other.z); }
        public double length() { return Math.hypot(Math.hypot(x, y), z); }
        public static Vector pointVelocity(Vector centerVelocity, Vector angularVelocity, Vector radiusFromCenter) {
            return new Vector(centerVelocity.x + angularVelocity.y * radiusFromCenter.z - angularVelocity.z * radiusFromCenter.y,
                centerVelocity.y + angularVelocity.z * radiusFromCenter.x - angularVelocity.x * radiusFromCenter.z,
                centerVelocity.z + angularVelocity.x * radiusFromCenter.y - angularVelocity.y * radiusFromCenter.x);
        }
    }
    public record Sample(long tick, long providerSequence, String continuityKey, Vector pointVelocity, Vector gravity) {
        public Sample {
            if (tick < 0 || providerSequence < 0 || continuityKey == null || continuityKey.isBlank()) throw new IllegalArgumentException("Invalid motion sample identity");
            java.util.Objects.requireNonNull(pointVelocity); java.util.Objects.requireNonNull(gravity);
        }
    }
    public record State(long eventSequence, double peak, boolean active, boolean armed, int quietTicks, Sample previous) {
        public static final State INITIAL = new State(0, 0, false, true, 0, null);
        public State {
            TransportProperties.finite(peak);
            if (eventSequence < 0 || peak < 0 || quietTicks < 0 || quietTicks > 100 || active && (!armed || eventSequence == 0))
                throw new IllegalArgumentException("Invalid impact sampler state");
        }
        public State paused() { return new State(eventSequence, peak, false, false, 0, null); }
    }
    public record Result(State state, TransportObservation.ImpactEvent event, Double strength) {}
    public static Result sample(State state, Sample now, TransportCalibration.Impulse k) {
        Sample old = state.previous();
        if (old != null && now.tick() == old.tick() && now.providerSequence() == old.providerSequence())
            return new Result(state, null, null); // Re-reading a cached sample is not a new observation.
        boolean continuous = old != null && now.tick() - old.tick() == 1
            && now.providerSequence() > old.providerSequence() && now.continuityKey().equals(old.continuityKey());
        if (!continuous) {
            // The very first baseline may start armed; a broken stream must first recover a quiet window.
            State baseline = old == null && state.armed() && state.eventSequence() == 0 ? state : state.paused();
            return new Result(new State(baseline.eventSequence(), baseline.peak(), false, baseline.armed(), 0, now), null, null);
        }
        Vector difference = now.pointVelocity().minus(old.pointVelocity());
        Vector acceleration = new Vector(difference.x() * 20, difference.y() * 20, difference.z() * 20);
        double j = Math.max(0, acceleration.minus(now.gravity()).length() - now.gravity().length() - k.noise()) / k.reference();
        boolean armed = state.armed(), active = state.active();
        int quiet = j <= k.end() ? Math.min(k.quietTicks(), state.quietTicks() + 1) : 0;
        long id = state.eventSequence(); double peak = state.peak();
        if (!armed) {
            if (quiet >= k.quietTicks()) armed = true;
        } else if (active) {
            peak = Math.max(peak, j);
            if (quiet >= k.quietTicks()) active = false;
        } else if (j >= k.start()) {
            id = Math.incrementExact(id); peak = j; active = true; quiet = 0;
        }
        var event = !armed ? null : active ? new TransportObservation.ImpactEvent(id, peak) : new TransportObservation.ImpactEvent(0, 0);
        return new Result(new State(id, peak, active, armed, quiet, now), event, j);
    }
}
