package cn.or15.cargoverse.cargo.transport.model;

/** Adjacent endpoint velocities sampled every ten ticks; no rolling history or per-tick comparisons. */
public final class TransportImpactSampler {
    public static final int SAMPLE_INTERVAL_TICKS = 10;
    private TransportImpactSampler() {}
    /** Durable event checkpoint only. Restore starts without a velocity baseline or an armed event. */
    public record State(long eventSequence, double peak, boolean active, boolean armed) {
        public static final State INITIAL = new State(0,0,false,true);
        public State {
            TransportProperties.finite(peak);
            if(eventSequence<0 || peak<0 || active && (!armed || eventSequence==0))
                throw new IllegalArgumentException("Invalid impact checkpoint");
        }
        public State paused() { return new State(eventSequence,peak,false,false); }
    }
    /** Server-thread-confined pair. Safe observations do not write the cargo ledger. */
    public static final class Samples {
        private final int interval;
        private final double tolerance;
        private double x,y,z,peak,change;
        private int count,comparisons;
        private long sequence,tick=-1,providerSequence=-1;
        private String key;
        private boolean active,armed,known;
        public Samples(State checkpoint,TransportCalibration.Motion settings,double tolerance) {
            if(!Double.isFinite(tolerance) || tolerance<=0) throw new IllegalArgumentException("Positive velocity tolerance required");
            interval=java.util.Objects.requireNonNull(settings).sampleIntervalTicks(); this.tolerance=tolerance;
            sequence=checkpoint.eventSequence(); peak=checkpoint.peak(); armed=checkpoint.armed() && sequence==0;
        }
        public boolean due(long now) { return tick<0 || now-tick>=interval; }
        public boolean sample(long now,long provider,String continuityKey,double vx,double vy,double vz) {
            if(now<0 || provider<0 || continuityKey==null || continuityKey.isBlank())
                throw new IllegalArgumentException("Invalid motion sample identity");
            TransportProperties.finite(vx); TransportProperties.finite(vy); TransportProperties.finite(vz);
            if(tick>=0 && now<tick) throw new IllegalArgumentException("Motion time went backwards");
            comparisons=0;
            if(!due(now)) return false;
            boolean continuous=count>0 && now-tick==interval && provider>providerSequence && continuityKey.equals(key);
            if(!continuous) {
                if(tick>=0 || sequence!=0) armed=false;
                active=false; known=false; count=1;
            } else {
                double dx=x-vx,dy=y-vy,dz=z-vz;
                change=Math.sqrt(dx*dx+dy*dy+dz*dz); known=true; comparisons=1; count=2;
                if(!armed) {
                    if(change<=tolerance) armed=true;
                } else if(active) {
                    peak=Math.max(peak,change);
                    if(change<=tolerance) active=false;
                } else if(change>tolerance) {
                    sequence=Math.incrementExact(sequence); peak=change; active=true;
                }
            }
            x=vx; y=vy; z=vz; tick=now; providerSequence=provider; key=continuityKey;
            return true;
        }
        public State checkpoint() { return new State(sequence,peak,active,armed); }
        public long eventSequence() { return sequence; }
        public double peak() { return peak; }
        public boolean active() { return active; }
        public boolean armed() { return armed; }
        public boolean known() { return known && armed; }
        public Double velocityChange() { return known?change:null; }
        public long tick() { return tick; }
        public int sampleCount() { return count; }
        public int comparisonCount() { return comparisons; }
        /** Allocate only for a business proposal or a low-frequency presentation query. */
        public TransportObservation.ImpactEvent event() {
            return !known()?null:active?new TransportObservation.ImpactEvent(sequence,peak):SAFE_EVENT;
        }
    }
    private static final TransportObservation.ImpactEvent SAFE_EVENT=new TransportObservation.ImpactEvent(0,0);
}
