package cn.or15.cargoverse.cargo.transport.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure read-only projection. Names never grant protection, mutate rules or calculate losses. */
public final class TransportPresentation {
    private TransportPresentation() {}
    public static final String PREFIX = "transport.cargoverse.";

    /** Stable wire bits for names, deliberately unrelated to model factor ordinals or old affix IDs. */
    public enum Trait {
        FRAGMENTS(1,"fragments"), POWDER(2,"powder"), VOLATILE(4,"volatile"),
        FRAGILE(8,"fragile"), WATER_SENSITIVE(16,"water_sensitive"), LIGHT_SENSITIVE(32,"light_sensitive"),
        COLD_SENSITIVE(64,"cold_sensitive"), HEAT_SENSITIVE(128,"heat_sensitive"),
        PERISHABLE(256,"perishable"), REFRIGERATE(512,"refrigerate"),
        LOW_PRESSURE(1024,"low_pressure"), HIGH_PRESSURE(2048,"high_pressure"), FROZEN(4096,"frozen_transport"),
        KEEP_DRY(8192,"keep_dry"), REQUIRES_LIGHT(16384,"requires_light"), KEEP_UPRIGHT(32768,"keep_upright");
        private final int bit;
        private final String id;
        Trait(int bit, String id) { this.bit=bit; this.id=id; }
        public int bit() { return bit; }
        public String key() { return PREFIX+"property."+id; }
    }
    public static final int ALL_TRAITS = 65535;
    public record Line(String key, List<String> arguments) {
        public Line { arguments = List.copyOf(arguments); }
        public static Line of(String suffix, String... arguments) { return new Line(PREFIX+suffix,List.of(arguments)); }
    }
    public record Status(TransportState.Factor factor, TransportEvaluator.Risk risk, int lostAmount) {}

    public static int traits(TransportProperties p) {
        int mask=0;
        if(p.containment()!=null) mask|=p.containment().requiredLevel()>=2?Trait.POWDER.bit:Trait.FRAGMENTS.bit;
        if(p.sealing()!=null && p.sealing().requiredLevel()==2) mask|=Trait.VOLATILE.bit;
        if(p.impact()!=null) mask|=Trait.FRAGILE.bit;
        if(p.waterExposure()!=null) mask|=Trait.WATER_SENSITIVE.bit;
        if(p.lightExposure()!=null) mask|=Trait.LIGHT_SENSITIVE.bit;
        if(p.humidity()!=null) mask|=Trait.KEEP_DRY.bit;
        if(p.minimumLight()!=null) mask|=Trait.REQUIRES_LIGHT.bit;
        if(p.tilt()!=null) mask|=Trait.KEEP_UPRIGHT.bit;
        if(p.temperature()!=null) {
            if(p.temperature().min()!=null) mask|=Trait.COLD_SENSITIVE.bit;
            if(p.temperature().max()!=null) mask|=p.declarations()!=null && p.declarations().entries().stream().anyMatch(e->e.type().name().equals("frozen_transport"))
                ?Trait.FROZEN.bit:Trait.HEAT_SENSITIVE.bit;
        }
        if(p.aging()!=null) { mask|=Trait.PERISHABLE.bit; if(refrigerationHelps(p)) mask|=Trait.REFRIGERATE.bit; }
        if(p.pressure()!=null) {
            if(p.pressure().min()!=null) mask|=Trait.LOW_PRESSURE.bit;
            if(p.pressure().max()!=null) mask|=Trait.HIGH_PRESSURE.bit;
        }
        return mask;
    }

    /** A colder, reachable safe curve section must actually age more slowly. */
    private static boolean refrigerationHelps(TransportProperties p) {
        var curve=p.aging().temperatureRates();
        double min=p.temperature()==null || p.temperature().min()==null?Double.NEGATIVE_INFINITY:p.temperature().min();
        double max=p.temperature()==null || p.temperature().max()==null?Double.POSITIVE_INFINITY:p.temperature().max();
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<curve.rates().size();i++) {
            double low=i==0?Double.NEGATIVE_INFINITY:curve.breakpoints().get(i-1);
            double high=i==curve.breakpoints().size()?Double.POSITIVE_INFINITY:curve.breakpoints().get(i);
            if(Math.max(low,min)>=Math.min(high,max)) continue;
            double rate=curve.rates().get(i);
            if(best<rate) return true;
            best=Math.min(best,rate);
        }
        return false;
    }

    public static List<String> traitKeys(int mask) {
        if(mask<0 || (mask & ~ALL_TRAITS)!=0) throw new IllegalArgumentException("Invalid transport traits");
        var keys=new ArrayList<String>();
        for(var trait:Trait.values()) if((mask & trait.bit)!=0) keys.add(trait.key());
        return List.copyOf(keys);
    }
    public static List<String> compactTraitKeys(TransportProperties p) {
        var keys=new ArrayList<>(traitKeys(traits(p)));
        combine(keys,Trait.COLD_SENSITIVE,Trait.HEAT_SENSITIVE,"temperature_sensitive");
        combine(keys,Trait.LOW_PRESSURE,Trait.HIGH_PRESSURE,"pressure_sensitive");
        if(keys.contains(Trait.REFRIGERATE.key())) {
            keys.remove(Trait.REFRIGERATE.key());
            keys.set(keys.indexOf(Trait.PERISHABLE.key()),PREFIX+"property.perishable_refrigerate");
        }
        return List.copyOf(keys);
    }
    private static void combine(List<String> keys,Trait first,Trait second,String combined) {
        if(keys.contains(first.key()) && keys.contains(second.key())) {
            keys.set(keys.indexOf(first.key()),PREFIX+"property."+combined); keys.remove(second.key());
        }
    }
    public static List<Line> capabilities(TransportCapabilities c) {
        if(c.declarations()!=null) return c.declarations().entries().stream().map(e->TransportTypes.explanation(e,"")).toList();
        return List.of(Line.of("capability.containment."+c.containmentLevel()),Line.of("capability.sealing."+c.sealingLevel()),
            Line.of("capability.cushioning",Integer.toString(c.cushioningLevel())),
            Line.of("capability.insulation",Integer.toString(c.insulationLevel())),
            Line.of("capability.thermal_control",Integer.toString(c.thermalControlLevel())),
            Line.of("capability.light_blocking",Integer.toString(c.lightBlockingLevel())),
            Line.of("capability.pressure_resistance",Integer.toString(c.pressureResistanceLevel())));
    }

    /** Preview only: structural gaps do not mean exposure or loss has occurred. Impacts need a real event. */
    public static List<Line> loadingGaps(TransportProperties p,TransportCapabilities c) {
        var lines=new ArrayList<Line>();
        if(p.containment()!=null && c.containmentLevel()<p.containment().requiredLevel())
            lines.add(Line.of("gap.containment",Integer.toString(p.containment().requiredLevel()),Integer.toString(c.containmentLevel())));
        if(p.sealing()!=null && c.sealingLevel()<p.sealing().requiredLevel())
            lines.add(Line.of("gap.sealing",Integer.toString(p.sealing().requiredLevel()),Integer.toString(c.sealingLevel())));
        if(p.waterExposure()!=null && c.sealingLevel()<1) lines.add(Line.of("gap.water"));
        return List.copyOf(lines);
    }

    public static List<TransportState.Factor> factors(TransportProperties p) {
        var out=new ArrayList<TransportState.Factor>();
        if(p.containment()!=null) out.add(TransportState.Factor.CONTAINMENT);
        if(p.sealing()!=null) out.add(TransportState.Factor.SEALING);
        if(p.impact()!=null) out.add(TransportState.Factor.IMPACT);
        if(p.waterExposure()!=null) out.add(TransportState.Factor.WATER);
        if(p.lightExposure()!=null || p.minimumLight()!=null) out.add(TransportState.Factor.LIGHT);
        if(p.humidity()!=null) out.add(TransportState.Factor.HUMIDITY);
        if(p.tilt()!=null) out.add(TransportState.Factor.TILT);
        if(p.temperature()!=null) out.add(TransportState.Factor.TEMPERATURE);
        if(p.pressure()!=null) out.add(TransportState.Factor.PRESSURE);
        if(p.aging()!=null) out.add(TransportState.Factor.AGING);
        return List.copyOf(out);
    }
    /** No report, stale report or paused carrier is unknown, even when saved internal state looks safe. */
    public static List<Status> statuses(TransportSession session,long tick,boolean active) {
        var factors=new ArrayList<>(factors(session.rules().properties()));
        if(session.rules().needsPressure() && !factors.contains(TransportState.Factor.PRESSURE)) factors.add(TransportState.Factor.PRESSURE);
        return factors.stream().map(factor->{
            var reading=active?session.report().current(factor,tick):null;
            return new Status(factor,reading==null?TransportEvaluator.Risk.UNKNOWN:reading.risk(),reading==null?0:reading.lostAmount());
        }).sorted(java.util.Comparator.comparingInt(s->priority(s.risk()))).toList();
    }
    private static int priority(TransportEvaluator.Risk risk) {
        return switch(risk) { case LOSS->0; case EXPOSED->1; case GAP->2; case UNKNOWN->3; case SAFE->4; };
    }
    public static String factorKey(TransportState.Factor factor) { return PREFIX+"factor."+factor.name().toLowerCase(Locale.ROOT); }
    /** Current mechanical values only, respecting each report channel's freshness. Never resample for UI. */
    public static List<Line> mechanicalReadings(TransportSession session,long tick,boolean active) {
        var out=new ArrayList<Line>(); var structure=session.state().interior().structure();
        if(session.rules().properties().impact()!=null) {
            var reading=active?session.report().current(TransportState.Factor.IMPACT,tick):null;
            boolean known=reading!=null && reading.risk()!=TransportEvaluator.Risk.UNKNOWN && structure.velocityChange()!=null;
            out.add(Line.of("hud.velocity_change",known?number(structure.velocityChange()):"---",number(TransportAbilityResponse.impactTolerance(session.rules()))));
        }
        if(session.rules().properties().tilt()!=null) {
            var reading=active?session.report().current(TransportState.Factor.TILT,tick):null;
            boolean known=reading!=null && reading.risk()!=TransportEvaluator.Risk.UNKNOWN && structure.tiltDegrees()!=null;
            out.add(Line.of("hud.tilt",known?number(structure.tiltDegrees()):"---",number(session.rules().properties().tilt().max())));
        }
        return List.copyOf(out);
    }
    public static String riskKey(TransportEvaluator.Risk risk) { return PREFIX+"risk."+risk.name().toLowerCase(Locale.ROOT); }
    public static String riskKey(TransportState.Factor factor,TransportEvaluator.Risk risk) {
        return factor==TransportState.Factor.AGING && risk==TransportEvaluator.Risk.EXPOSED?PREFIX+"risk.aging":riskKey(risk);
    }
    public static String number(double value) {
        if(!Double.isFinite(value)) throw new IllegalArgumentException("Unknown is not a number");
        return BigDecimal.valueOf(value).setScale(1,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
