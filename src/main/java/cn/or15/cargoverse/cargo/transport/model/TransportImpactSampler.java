package cn.or15.cargoverse.cargo.transport.model;

/** Exact incremental velocity diameter. Runtime samples never belong to the persisted cargo ledger. */
public final class TransportImpactSampler {
    private TransportImpactSampler() {}
    /** Durable event checkpoint only. Restore always disarms and starts a fresh runtime window. */
    public record State(long eventSequence, double peak, boolean active, boolean armed, int quietTicks) {
        public static final State INITIAL = new State(0,0,false,true,0);
        public State {
            TransportProperties.finite(peak);
            if(eventSequence<0 || peak<0 || quietTicks<0 || quietTicks>100 || active && (!armed || eventSequence==0))
                throw new IllegalArgumentException("Invalid impact checkpoint");
        }
        public State paused() { return new State(eventSequence,peak,false,false,0); }
    }
    /** Server-thread-confined fixed arrays, reused for an entire load. No per-sample allocation. */
    public static final class Window {
        private final TransportCalibration.Motion settings;
        private final double tolerance;
        private final double[] x,y,z,maxLaterSquared;
        private int head,count,quiet,comparisons;
        private long sequence,tick=-1,providerSequence=-1;
        private String key;
        private double peak,change;
        private boolean active,armed,known;
        public Window(State checkpoint,TransportCalibration.Motion settings,double tolerance) {
            if(!Double.isFinite(tolerance) || tolerance<=0) throw new IllegalArgumentException("Positive velocity tolerance required");
            this.settings=java.util.Objects.requireNonNull(settings); this.tolerance=tolerance;
            int capacity=settings.windowTicks()+1;
            x=new double[capacity]; y=new double[capacity]; z=new double[capacity]; maxLaterSquared=new double[capacity];
            sequence=checkpoint.eventSequence(); peak=checkpoint.peak();
            armed=checkpoint.armed() && sequence==0; // A non-empty checkpoint has no continuous samples.
        }
        public boolean sample(long now,long provider,String continuityKey,double vx,double vy,double vz) {
            if(now<0 || provider<0 || continuityKey==null || continuityKey.isBlank())
                throw new IllegalArgumentException("Invalid motion sample identity");
            TransportProperties.finite(vx); TransportProperties.finite(vy); TransportProperties.finite(vz);
            if(tick>=0 && now<tick) throw new IllegalArgumentException("Motion time went backwards");
            if(now==tick && provider==providerSequence && continuityKey.equals(key)) return false;
            comparisons=0;
            boolean continuous=count>0 && now-tick==1 && provider>providerSequence && continuityKey.equals(key);
            if(!continuous) {
                if(tick>=0 || sequence!=0) armed=false;
                active=false; quiet=0; head=0; count=0; known=false;
            } else {
                if(count==x.length) { head=(head+1)%x.length; count--; }
                double squared=0;
                for(int i=0;i<count;i++) {
                    int slot=(head+i)%x.length;
                    double dx=x[slot]-vx,dy=y[slot]-vy,dz=z[slot]-vz;
                    // All later endpoints expire AFTER this slot: its cached maximum stays exact
                    // until the slot itself leaves the ring. Only new pairs need computing.
                    maxLaterSquared[slot]=Math.max(maxLaterSquared[slot],dx*dx+dy*dy+dz*dz);
                    squared=Math.max(squared,maxLaterSquared[slot]); comparisons++;
                }
                change=Math.sqrt(squared); known=true;
                boolean full=count>=settings.windowTicks();
                quiet=change<=tolerance && (armed || full)?Math.min(settings.quietTicks(),quiet+1):0;
                if(!armed) {
                    if(full && quiet>=settings.quietTicks()) armed=true;
                } else if(active) {
                    peak=Math.max(peak,change);
                    if(quiet>=settings.quietTicks()) active=false;
                } else if(change>tolerance) {
                    sequence=Math.incrementExact(sequence); peak=change; active=true; quiet=0;
                }
            }
            int tail=(head+count)%x.length;
            x[tail]=vx; y[tail]=vy; z[tail]=vz; maxLaterSquared[tail]=0; count++;
            tick=now; providerSequence=provider; key=continuityKey;
            return true;
        }
        public State checkpoint() { return new State(sequence,peak,active,armed,quiet); }
        public long eventSequence() { return sequence; }
        public double peak() { return peak; }
        public boolean active() { return active; }
        public boolean armed() { return armed; }
        public boolean known() { return known && armed; }
        public Double velocityChange() { return known?change:null; }
        public long tick() { return tick; }
        public int sampleCount() { return count; }
        public int comparisonCount() { return comparisons; }
        /** Allocate an event only for a business proposal or a low-frequency presentation query. */
        public TransportObservation.ImpactEvent event() {
            return !known()?null:active?new TransportObservation.ImpactEvent(sequence,peak):SAFE_EVENT;
        }
    }
    private static final TransportObservation.ImpactEvent SAFE_EVENT=new TransportObservation.ImpactEvent(0,0);
}
