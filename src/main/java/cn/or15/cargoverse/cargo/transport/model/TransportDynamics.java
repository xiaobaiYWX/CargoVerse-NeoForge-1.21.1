package cn.or15.cargoverse.cargo.transport.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Implemented physical state evolution only: no exposure counters, inventory mutation or loss decisions.
 * Cargo boundaries split exact paths for integration; they never change a container's response.
 * One environment step combines a passive exchange valve with bounded constant device output.
 */
final class TransportDynamics {
    private TransportDynamics() {}
    record ThermalPiece(double ticks, double start, double end, double midpoint) {}
    /** Analytic exponential pieces split at target/safety/aging boundaries, never per elapsed tick. */
    static List<ThermalPiece> temperature(double initial, double outside, double ticks,
                                                 TransportSnapshot rules, TransportCapabilities.Settings settings) {
        var response = TransportAbilityResponse.thermal(rules.capabilities(), rules.calibration());
        double tau = response.exchangeTauTicks();
        var output=TransportControls.temperature(rules,settings,initial);
        List<Double> boundaries = new ArrayList<>();
        if (rules.properties().temperature() != null) addBounds(boundaries, rules.properties().temperature());
        if (rules.properties().aging() != null) boundaries.addAll(rules.properties().aging().temperatureRates().breakpoints());
        return scalar(initial,outside,ticks,tau,output,boundaries).stream()
            .map(p->new ThermalPiece(p.ticks(),p.start(),p.end(),p.midpoint())).toList();
    }
    record ScalarPiece(double ticks,double start,double end,double midpoint,double equilibrium,double tau) {}
    static List<ScalarPiece> scalar(double initial,double outside,double ticks,double tau,
                                    TransportControls.Output output,List<Double> sourceBoundaries) {
        var boundaries=new ArrayList<>(sourceBoundaries);
        if(output.minimum()!=null) boundaries.add(output.minimum());
        if(output.maximum()!=null) boundaries.add(output.maximum());
        List<ScalarPiece> pieces = new ArrayList<>();
        double left = ticks, t = initial;
        for (int step = 0; left > 0 && step < boundaries.size() * 2 + 8; step++) {
            double passive = (outside - t) / tau;
            double active = output.perTick(t,passive);
            double equilibrium = outside + active * tau;
            double end = evolve(t, equilibrium, left, tau), duration = left;
            for (double boundary : boundaries) {
                if (boundary > Math.min(t, end) && boundary < Math.max(t, end)) {
                    double crossing = crossing(t, equilibrium, boundary, tau);
                    if (crossing > 0 && crossing < duration) { duration = crossing; end = boundary; }
                }
            }
            pieces.add(new ScalarPiece(duration,t,end,evolve(t,equilibrium,duration/2,tau),equilibrium,tau));
            left = Math.max(0, left - duration); t = end;
        }
        if (left > 0) throw new IllegalStateException("Thermal segment bound exceeded");
        return pieces;
    }
    private static void addBounds(List<Double> list, TransportProperties.Range range) {
        if (range.min() != null) list.add(range.min()); if (range.max() != null) list.add(range.max());
    }
    private static double evolve(double start, double equilibrium, double duration, double tau) {
        return start + (equilibrium - start) * -Math.expm1(-duration / tau);
    }
    private static double crossing(double start, double equilibrium, double boundary, double tau) {
        return -tau * Math.log1p((boundary - start) / (start - equilibrium));
    }

    record PressurePiece(double ticks, double start, double end, int effectiveSealing, boolean releasing,
                         double equilibrium,double tau) {
        PressurePiece(double ticks,double start,double end,int seal,boolean releasing) {
            this(ticks,start,end,seal,releasing,end,1);
        }
    }
    static List<PressurePiece> pressure(double inside, boolean releasing, double outside, double ticks,
                                       TransportSnapshot rules,TransportCapabilities.Settings settings) {
        var response=TransportAbilityResponse.pressure(rules.capabilities(),rules.calibration());
        var k=rules.calibration(); double max=response.maximumDifference();
        var output=TransportControls.scalar(rules,settings,"pressure",inside,outside);
        var bounds=new ArrayList<Double>();
        if(rules.properties().pressure()!=null) addBounds(bounds,rules.properties().pressure());
        if(response.holdsPressure()) {
            bounds.add(outside-max); bounds.add(outside+max);
            bounds.add(outside-max*k.resealRatio()); bounds.add(outside+max*k.resealRatio());
        }
        List<PressurePiece> pieces=new ArrayList<>();
        double left=ticks,value=inside; boolean open=releasing && response.holdsPressure();
        for(int step=0;left>0 && step<64;step++) {
            double diff=Math.abs(value-outside);
            if(response.holdsPressure()) {
                double direction=(outside-value)/k.exchange().pressureTau(response.sealingLevel());
                direction+=output.perTick(value,direction);
                if(open && diff<=max*k.resealRatio()+1e-12) open=false;
                else if(!open && (diff>max || diff>=max-1e-12 && direction*(value-outside)>0)) open=true;
            }
            int seal=open?0:response.sealingLevel();
            var piece=scalar(value,outside,left,k.exchange().pressureTau(seal),output,bounds).getFirst();
            double end=piece.end();
            boolean endOpen=open;
            if(response.holdsPressure()) {
                double endDiff=Math.abs(end-outside);
                if(open && endDiff<=max*k.resealRatio()+1e-12) endOpen=false;
                else if(!open && endDiff>max) endOpen=true;
            }
            pieces.add(new PressurePiece(piece.ticks(),value,end,seal,endOpen,piece.equilibrium(),piece.tau()));
            value=end; left=Math.max(0,left-piece.ticks()); open=endOpen;
        }
        if(left>0) throw new IllegalStateException("Pressure segment bound exceeded");
        return pieces;
    }
    static double unsafePressureTicks(PressurePiece piece, TransportProperties.Range range) {
        if (piece.start() == piece.end()) return range.safe(piece.start()) ? 0 : piece.ticks();
        List<Double> splits = new ArrayList<>(List.of(0.0, piece.ticks()));
        List<Double> bounds = new ArrayList<>(); addBounds(bounds, range);
        for (double b : bounds) if (b > Math.min(piece.start(), piece.end()) && b < Math.max(piece.start(), piece.end()))
                    splits.add(crossing(piece.start(), piece.equilibrium(), b, piece.tau()));
        splits.sort(Double::compare);
        double unsafe = 0;
        for (int i = 1; i < splits.size(); i++) {
            double from = splits.get(i - 1), to = splits.get(i);
            double p = evolve(piece.start(), piece.equilibrium(), (from + to) / 2, piece.tau());
            if (!range.safe(p)) unsafe += to - from;
        }
        return unsafe;
    }
    static List<ScalarPiece> humidity(double initial,double outside,double ticks,int effectiveSealing,
                                      TransportSnapshot rules,TransportCapabilities.Settings settings) {
        var boundaries=new ArrayList<Double>();
        if(rules.properties().humidity()!=null) addBounds(boundaries,rules.properties().humidity());
        return scalar(initial,outside,ticks,rules.calibration().exchange().humidityTau(effectiveSealing),
            TransportControls.scalar(rules,settings,"humidity",initial,outside),boundaries);
    }
}
