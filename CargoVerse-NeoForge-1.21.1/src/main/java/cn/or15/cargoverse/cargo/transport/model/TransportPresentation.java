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
        POWDER(2,"powder"), VOLATILE(4,"volatile"),
        FRAGILE(8,"fragile"), WATER_SENSITIVE(16,"water_sensitive"), LIGHT_SENSITIVE(32,"light_sensitive"),
        COLD_SENSITIVE(64,"cold_sensitive"), HEAT_SENSITIVE(128,"heat_sensitive"),
        WARM(256,"warm_transport"),
        PRESSURE(1024,"pressure_sensitive"), FROZEN(4096,"frozen_transport"),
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
    public record Status(TransportState.Factor factor, TransportEvaluator.Risk risk) {}

    public static int traits(TransportProperties p) {
        int mask=0;
        if(p.containment()!=null) mask|=Trait.POWDER.bit;
        if(p.sealing()!=null) mask|=Trait.VOLATILE.bit;
        if(p.impact()!=null) mask|=Trait.FRAGILE.bit;
        if(p.waterExposure()!=null) mask|=Trait.WATER_SENSITIVE.bit;
        if(p.lightExposure()!=null) mask|=Trait.LIGHT_SENSITIVE.bit;
        if(p.keepDry()!=null) mask|=Trait.KEEP_DRY.bit;
        if(p.minimumLight()!=null) mask|=Trait.REQUIRES_LIGHT.bit;
        if(p.tilt()!=null) mask|=Trait.KEEP_UPRIGHT.bit;
        if(p.coldLimit()!=null || p.temperature()!=null && p.temperature().min()!=null) mask|=Trait.COLD_SENSITIVE.bit;
        if(p.heatLimit()!=null || p.temperature()!=null && p.temperature().max()!=null) mask|=Trait.HEAT_SENSITIVE.bit;
        if(p.frozenExposure()!=null) mask|=Trait.FROZEN.bit;
        if(p.warmExposure()!=null || p.aging()!=null) mask|=Trait.WARM.bit;
        if(p.pressure()!=null) mask|=Trait.PRESSURE.bit;
        return mask;
    }

    public static List<String> traitKeys(int mask) {
        if(mask<0 || (mask & ~ALL_TRAITS)!=0) throw new IllegalArgumentException("Invalid transport traits");
        var keys=new ArrayList<String>();
        for(var trait:Trait.values()) if((mask & trait.bit)!=0) keys.add(trait.key());
        return List.copyOf(keys);
    }
    public static List<String> compactTraitKeys(TransportProperties p) {
        var keys=new ArrayList<>(traitKeys(traits(p)));
        if(!p.hasConflictingClimateBounds()) combine(keys,Trait.COLD_SENSITIVE,Trait.HEAT_SENSITIVE,"temperature_sensitive");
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
            Line.of("capability.light_blocking",Integer.toString(c.lightBlockingLevel())));
    }

    /** Preview only: structural gaps do not mean exposure or loss has occurred. Impacts need a real event. */
    public static List<Line> loadingGaps(TransportProperties p,TransportCapabilities c) {
        var lines=new ArrayList<Line>();
        if(p.containment()!=null && c.containmentLevel()<p.containment().requiredLevel())
            lines.add(Line.of("gap.containment",Integer.toString(p.containment().requiredLevel()),Integer.toString(c.containmentLevel())));
        if(p.sealing()!=null && c.sealingLevel()<p.sealing().requiredLevel())
            lines.add(Line.of("gap.sealing",Integer.toString(p.sealing().requiredLevel()),Integer.toString(c.sealingLevel())));
        if(p.keepDry()!=null && !c.hasWaterproofBody()) lines.add(Line.of("gap.water"));
        if(p.waterExposure()!=null && c.sealingLevel()==0) lines.add(Line.of("gap.legacy_water"));
        if(p.pressure()!=null && !c.hasPressureControl() && p.pressureUsesAltitude())
            lines.add(Line.of("gap.altitude",bound(p.pressure().min()),bound(p.pressure().max())));
        if(p.needsTemperature() && !c.hasVacuumInsulation()) lines.add(Line.of("gap.climate"));
        if((p.frozenExposure()!=null || p.warmExposure()!=null || p.aging()!=null) && !c.hasThermalControl())
            lines.add(Line.of("gap.thermal_protection"));
        return List.copyOf(lines);
    }

    private static String bound(Double value) { return value==null?"—":number(value); }

    public static List<TransportState.Factor> factors(TransportProperties p) {
        var out=new ArrayList<TransportState.Factor>();
        if(p.containment()!=null) out.add(TransportState.Factor.CONTAINMENT);
        if(p.sealing()!=null) out.add(TransportState.Factor.SEALING);
        if(p.impact()!=null) out.add(TransportState.Factor.IMPACT);
        if(p.waterExposure()!=null) out.add(TransportState.Factor.WATER);
        if(p.lightExposure()!=null) out.add(TransportState.Factor.LIGHT);
        if(p.minimumLight()!=null) out.add(TransportState.Factor.LIGHT_LOWER);
        if(p.keepDry()!=null) out.add(TransportState.Factor.HUMIDITY);
        if(p.tilt()!=null) out.add(TransportState.Factor.TILT);
        if(p.temperature()!=null) out.add(TransportState.Factor.TEMPERATURE);
        if(p.coldLimit()!=null) out.add(TransportState.Factor.TEMPERATURE_LOWER);
        if(p.heatLimit()!=null) out.add(TransportState.Factor.TEMPERATURE_UPPER);
        if(p.pressure()!=null) out.add(TransportState.Factor.PRESSURE);
        if(p.aging()!=null) out.add(TransportState.Factor.AGING);
        if(p.frozenExposure()!=null) out.add(TransportState.Factor.FROZEN_EXPOSURE);
        if(p.warmExposure()!=null) out.add(TransportState.Factor.WARM_EXPOSURE);
        return List.copyOf(out);
    }
    /** No report, stale report or paused carrier is unknown, even when saved internal state looks safe. */
    public static List<Status> statuses(TransportSession session,long tick,boolean active) {
        return factors(session.rules().properties()).stream().map(factor->{
            var reading=active?session.report().current(factor,tick):null;
            var risk=reading==null?TransportEvaluator.Risk.UNKNOWN:reading.risk();
            return new Status(factor,risk==TransportEvaluator.Risk.LOSS?TransportEvaluator.Risk.EXPOSED:risk);
        }).sorted(java.util.Comparator.comparingInt(s->priority(s.risk()))).toList();
    }
    private static int priority(TransportEvaluator.Risk risk) {
        return switch(risk) { case LOSS,EXPOSED->0; case GAP->1; case UNKNOWN->2; case SAFE->3; case PROTECTED->4; };
    }
    public static String riskKey(TransportEvaluator.Risk risk) { return PREFIX+"risk."+risk.name().toLowerCase(Locale.ROOT); }
    public static String number(double value) {
        if(!Double.isFinite(value)) throw new IllegalArgumentException("Unknown is not a number");
        return BigDecimal.valueOf(value).setScale(1,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
