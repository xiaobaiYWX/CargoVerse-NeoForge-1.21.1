package cn.or15.cargoverse.cargo.transport.model;

/** Atomic transport-only save envelope. It owns no cargo identity, quantity, inventory or wallet. */
public record TransportSession(TransportSnapshot rules, TransportCapabilities.Settings settings,
                               TransportState state, TransportImpactSampler.State impactSampler, TransportReport report) {
    public TransportSession(TransportSnapshot rules, TransportCapabilities.Settings settings,
                            TransportState state, TransportImpactSampler.State impactSampler) {
        this(rules, settings, state, impactSampler, TransportReport.EMPTY);
    }
    public TransportSession {
        java.util.Objects.requireNonNull(rules); java.util.Objects.requireNonNull(settings);
        java.util.Objects.requireNonNull(state); java.util.Objects.requireNonNull(impactSampler);
        java.util.Objects.requireNonNull(report);
        rules.validate(settings);
        if (impactSampler.eventSequence() < state.impactSequence())
            throw new IllegalArgumentException("Impact sampler sequence cannot precede settled event sequence");
    }
    public TransportSession paused() { return new TransportSession(rules, settings, state.paused(), impactSampler.paused()); }
    /** Draft only: the loading transaction must freeze actual carrier capabilities before commit. */
    public static TransportSession draft(TransportProperties properties) {
        return new TransportSession(new TransportSnapshot(1,properties,TransportCapabilities.NONE,null,TransportCalibration.DEFAULT),
            new TransportCapabilities.Settings(TransportCapabilities.Mode.OFF,0),TransportState.EMPTY,TransportImpactSampler.State.INITIAL);
    }
    public boolean compatibleWith(TransportSnapshot currentRules) { return rules.compatibleWith(currentRules); }
}
