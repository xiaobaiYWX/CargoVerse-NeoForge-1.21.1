package cn.or15.cargoverse.cargo.transport.model;

import net.minecraft.resources.ResourceLocation;
import java.util.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportProperties.*;

/** Code-owned vocabulary. IDs select parameter schemas and common processes, never custom handlers. */
public final class TransportTypes {
    private TransportTypes() {}
    public enum Side { CONDITION, ABILITY }
    public enum Process { DIRECT, EXPOSURE, MECHANICAL_EVENT, PASSIVE, CONTROL }
    /** A GUI source rectangle; decal models use a separate, complete PNG. */
    public record Artwork(ResourceLocation texture, int width, int height,
                          int u, int v, int textureWidth, int textureHeight) {
        public Artwork(ResourceLocation texture,int width,int height) {
            this(texture,width,height,0,0,width,height);
        }
        public Artwork {
            Objects.requireNonNull(texture);
            if(width<=0 || height<=0 || u<0 || v<0 || (long)u+width>textureWidth || (long)v+height>textureHeight)
                throw new IllegalArgumentException("Icon region must fit its texture");
        }
    }
    public record Type(String name, Side side, Process process, Set<String> slots,
                       Artwork artwork, Artwork decalArtwork) {
        public Type { slots = Set.copyOf(slots); Objects.requireNonNull(artwork); }
        public String id() { return "cargoverse:" + name; }
        public String nameKey() { return "transport.cargoverse.type." + side.name().toLowerCase(Locale.ROOT) + "." + name; }
        public String descriptionKey() { return nameKey() + ".description"; }
        public ResourceLocation icon() { return artwork.texture(); }
    }
    private static Type condition(String name, Process process, int u,int v,int width,int height, String... slots) {
        return new Type(name,Side.CONDITION,process,Set.of(slots),atlas(u,v,width,height),
            new Artwork(ResourceLocation.parse("cargoverse:textures/block/decal/transport/"+name+".png"),
                28,name.equals("light_sensitive")?28:27));
    }
    private static Type ability(String name, Process process,int u,int v,int width,int height, String... slots) {
        return new Type(name,Side.ABILITY,process,Set.of(slots),atlas(u,v,width,height),null);
    }
    private static Artwork atlas(int u,int v,int width,int height) {
        return new Artwork(ResourceLocation.parse("cargoverse:textures/gui/transport/icons.png"),width,height,u,v,256,256);
    }
    public static final List<Type> CONDITIONS = List.of(
        condition("fragile", Process.MECHANICAL_EVENT, 0,67,28,27, "structure.velocity_change.max"),
        condition("keep_upright", Process.EXPOSURE, 96,67,28,27, "structure.tilt.max"),
        condition("keep_dry", Process.EXPOSURE, 160,67,28,27, "weather.wet"),
        condition("warm_transport", Process.EXPOSURE, 33,99,28,27, "thermal.warm"),
        condition("frozen_transport", Process.EXPOSURE, 0,99,28,27, "thermal.frozen"),
        condition("cold_sensitive", Process.EXPOSURE, 64,99,28,27, "temperature.min"),
        condition("heat_sensitive", Process.EXPOSURE, 96,99,28,27, "temperature.max"),
        condition("light_sensitive", Process.EXPOSURE, 192,66,28,28, "light.max"),
        condition("requires_light", Process.EXPOSURE, 224,67,28,27, "light.min"),
        condition("pressure_sensitive", Process.EXPOSURE, 64,67,28,27, "pressure.range"),
        condition("powder", Process.DIRECT, 32,67,28,27, "containment.required"),
        condition("volatile", Process.DIRECT, 128,67,28,27, "sealing.required"));
    // Ability artwork follows the type. Levels remain part of ability names and data.
    public static final List<Type> ABILITIES = List.of(
        ability("containment", Process.DIRECT, 32,37,27,25, "containment.level"),
        ability("sealing", Process.PASSIVE, 0,37,30,25, "sealing.level"),
        ability("pressure_control", Process.CONTROL, 160,8,29,22, "altitude.protection"),
        ability("waterproof_body", Process.DIRECT, 224,0,24,30, "weather.wet"),
        ability("cushioning", Process.PASSIVE, 128,3,30,27, "structure.velocity_change.bonus"),
        ability("orientation_control", Process.CONTROL, 192,2,25,28, "structure.orientation"),
        ability("vacuum_insulation", Process.PASSIVE, 32,2,29,28, "climate.insulation"),
        ability("thermal_control", Process.CONTROL, 96,7,32,23, "thermal.protection"),
        ability("light_blocking", Process.PASSIVE, 64,1,31,29, "light.reduction"),
        ability("internal_lighting", Process.CONTROL, 0,1,28,29, "light.lighting"));
    public static Type require(Side side, String id) {
        return (side == Side.CONDITION ? CONDITIONS : ABILITIES).stream().filter(t -> t.id().equals(id))
            .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown " + side + " type " + id));
    }

    public static int requiredLevel(Type type) {
        return switch(type.name()) {
            case "powder","volatile"->1;
            default->throw new IllegalArgumentException("Not a material requirement: "+type.id());
        };
    }
    public sealed interface Parameters permits MaterialLoss, ExposureLoss, Bound, Pressure, Fragile, Level, Scalar, Integral, Flag {}
    public record MaterialLoss(Loss loss) implements Parameters {
        public MaterialLoss { Objects.requireNonNull(loss); }
    }
    public record ExposureLoss(Loss loss) implements Parameters {
        public ExposureLoss { Objects.requireNonNull(loss); }
    }
    public record Bound(double value, Double preferred, Loss loss) implements Parameters {
        public Bound { finite(value); if (preferred != null) finite(preferred); Objects.requireNonNull(loss); }
    }
    public record Pressure(Double min, Double max, Double preferred, Loss loss, boolean altitude) implements Parameters {
        public Pressure(Double min, Double max, Double preferred, Loss loss) {
            this(min,max,preferred,loss,false);
        }
        public Pressure {
            new Range(min, max, loss);
            if (preferred != null && (min != null && preferred < min || max != null && preferred > max))
                throw new IllegalArgumentException("Preferred pressure outside the safety range");
            if (!altitude && (min != null && min < 0 || max != null && max < 0)) throw new IllegalArgumentException("Negative pressure");
            if (preferred != null) finite(preferred);
        }
    }
    public record Fragile(double maximumVelocityChange, int damageAmount) implements Parameters {
        public Fragile { positive(maximumVelocityChange); if (damageAmount <= 0) throw new IllegalArgumentException("Invalid damage amount"); }
    }
    public record Level(int value) implements Parameters {
        public Level { TransportProperties.level(value, 0, 2); }
    }
    public record Scalar(double value) implements Parameters {
        public Scalar { finite(value); }
    }
    public record Integral(int value) implements Parameters {
        public Integral { TransportProperties.level(value, 0, 15); }
    }
    public record Flag() implements Parameters {}
    public record Entry(Type type, Parameters parameters,int level) {
        public Entry(Type type,Parameters parameters) { this(type,parameters,parameters instanceof Level l?l.value():1); }
        public Entry {
            Objects.requireNonNull(type); Objects.requireNonNull(parameters);
            if(type.side()==Side.CONDITION && level!=1 || type.side()==Side.ABILITY &&
                (parameters instanceof Level l?level!=l.value():level<1 || level>3))
                throw new IllegalArgumentException("Ability grade must match its declaration");
            if(type.side()==Side.ABILITY && (type.name().equals("light_blocking")||type.name().equals("internal_lighting")
                || type.name().equals("orientation_control")|| type.name().equals("waterproof_body")) && level!=1)
                throw new IllegalArgumentException("Single-grade ability requires level 1");
        }
    }
    /** Parameterized, medium-aware explanations. Call with the frozen entry during transport. */
    public static TransportPresentation.Line explanation(Entry e, String nativeUnit) {
        var args=new ArrayList<String>(); var p=e.parameters();
        if(p instanceof MaterialLoss) args.add(Integer.toString(requiredLevel(e.type())));
        else if(p instanceof Bound b) args.add(TransportPresentation.number(b.value()));
        else if(p instanceof Pressure r) { args.add(r.min()==null?"---":TransportPresentation.number(r.min())); args.add(r.max()==null?"---":TransportPresentation.number(r.max())); }
        else if(p instanceof Fragile f) { args.add(TransportPresentation.number(f.maximumVelocityChange())); args.add(Integer.toString(f.damageAmount())); args.add(nativeUnit); }
        else if(p instanceof Level l) args.add(Integer.toString(l.value()));
        else if(p instanceof Scalar s) args.add(TransportPresentation.number(s.value()));
        else if(p instanceof Integral i) args.add(Integer.toString(i.value()));
        Loss loss=p instanceof MaterialLoss r?r.loss():p instanceof Bound b?b.loss():p instanceof Pressure r?r.loss():p instanceof ExposureLoss exposure?exposure.loss():null;
        if(loss!=null) { args.add(Long.toString(loss.graceTicks())); args.add(Long.toString(loss.intervalTicks())); args.add(Integer.toString(loss.amount())); args.add(nativeUnit); }
        return new TransportPresentation.Line(p instanceof Pressure r && !r.altitude()
            ? e.type().descriptionKey().replace(".description",".legacy.description") : e.type().descriptionKey(),args);
    }
    public record Conditions(List<Entry> entries) {
        public Conditions { entries = canonical(entries, Side.CONDITION); }
        public TransportProperties compile() { return TransportConfiguration.compile(this); }
    }
    public record Abilities(List<Entry> entries) {
        public Abilities { entries = canonical(entries, Side.ABILITY); }
        public Entry get(String name) { return entries.stream().filter(e -> e.type().name().equals(name)).findFirst().orElse(null); }
        public double scalar(String name, double baseline) { var e = get(name); return e == null ? baseline : ((Scalar)e.parameters()).value(); }
        public int integer(String name, int baseline) {
            var e = get(name); return e == null ? baseline : e.parameters() instanceof Level l ? l.value() : ((Integral)e.parameters()).value();
        }
        public TransportConfiguration.CompiledAbilities compile() { return TransportConfiguration.compile(this); }
    }
    private static List<Entry> canonical(List<Entry> entries, Side side) {
        var sorted = new ArrayList<Entry>(); var occupied = new HashMap<String, String>();
        for (var e : entries) {
            if (!require(side, e.type().id()).equals(e.type())) throw new IllegalArgumentException("Unregistered transport descriptor");
            // The parameter schema is checked for programmatic construction as well as JSON loading.
            TransportConfiguration.validateEntry(e);
            for (String slot : e.type().slots()) {
                String previous = occupied.putIfAbsent(slot, e.type().id());
                if (previous != null)
                    throw new IllegalArgumentException("Duplicate effect " + slot + ": " + previous + " / " + e.type().id());
            }
            sorted.add(e);
        }
        sorted.sort(Comparator.comparing(e -> e.type().id()));
        return List.copyOf(sorted);
    }
}
