package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.util.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportTypes.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportProperties.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportJson.*;

/** Authoring and freezing boundary: typed declarations compile into the ONE existing evaluator. */
public final class TransportConfiguration {
    private TransportConfiguration() {}
    /** Live authoring uses only registered declarations; frozen envelopes have their own decoder. */
    public static TransportProperties authoredProperties(JsonObject o, String path) {
        return checked(path, () -> {
            if(o.has("transport") || o.has("transport_requirements"))
                throw error(path,"Use only transport_conditions for authored properties");
            return o.has("transport_conditions")
                ? conditions(o.get("transport_conditions"),path+".transport_conditions").compile()
                : TransportProperties.NONE;
        });
    }
    public static Conditions conditions(JsonElement json, String path) {
        return checked(path, () -> new Conditions(read(json, Side.CONDITION, path, false)));
    }
    public static Abilities abilities(JsonElement json, String path) {
        return checked(path, () -> new Abilities(read(json, Side.ABILITY, path, false)));
    }
    /** Version 6 snapshots may still carry the pre-simplification authoring fields. */
    static Conditions frozenConditions(JsonElement json, String path) {
        var entries = requireObject(json, path).deepCopy();
        entries.remove("cargoverse:fragments");
        var oldAging = entries.remove("cargoverse:perishable");
        var frozen = entries.getAsJsonObject("cargoverse:frozen_transport");
        if (oldAging != null && (frozen == null || !frozen.has("budget_ticks"))) {
            var old = requireObject(oldAging, path + ".perishable");
            var timed = new JsonObject();
            timed.add("budget_ticks", old.get("budget_ticks"));
            timed.add("loss", old.get("loss"));
            entries.add(frozen == null ? "cargoverse:warm_transport" : "cargoverse:frozen_transport", timed);
        } else if (frozen != null && frozen.has("max_temperature")) {
            var loss = frozen.getAsJsonObject("loss").deepCopy();
            frozen.addProperty("budget_ticks", Math.max(1, loss.get("grace_ticks").getAsLong()));
            loss.remove("grace_ticks");
            frozen.add("loss", loss);
            frozen.remove("max_temperature");
            frozen.remove("preferred_target");
        }
        for (var name : List.of("cold_sensitive", "heat_sensitive", "keep_dry", "pressure_sensitive")) {
            var old = entries.getAsJsonObject("cargoverse:" + name);
            if (old == null) continue;
            old.remove("preferred_target");
            if (name.equals("keep_dry")) old.remove("max_humidity");
        }
        return new Conditions(read(entries, Side.CONDITION, path, true));
    }

    static Abilities frozenAbilities(JsonElement json, String path) {
        var entries = requireObject(json, path).deepCopy();
        if (entries.remove("cargoverse:humidity_control") != null && !entries.has("cargoverse:waterproof_body"))
            entries.add("cargoverse:waterproof_body", new JsonObject());
        for (var name : List.of("pressure_control", "thermal_control", "vacuum_insulation")) {
            var old = entries.getAsJsonObject("cargoverse:" + name);
            if (old == null) continue;
            var flag = new JsonObject();
            if (old.has("level")) flag.add("level", old.get("level"));
            entries.add("cargoverse:" + name, flag);
        }
        for (var name : List.of("containment", "sealing")) {
            var old = entries.getAsJsonObject("cargoverse:" + name);
            if (old != null && intValue(old, "level", path + "." + name) == 2) old.addProperty("level", 1);
        }
        return abilities(entries, path);
    }

    private static List<Entry> read(JsonElement json, Side side, String path, boolean frozen) {
        var o = requireObject(json, path); var entries = new ArrayList<Entry>();
        for (var e : o.entrySet()) {
            var type = TransportTypes.require(side, e.getKey());
            String p=path+"."+e.getKey();
            var fields=requireObject(e.getValue(),p);
            boolean separateGrade=side==Side.ABILITY && !type.name().equals("containment") && !type.name().equals("sealing");
            int grade=separateGrade && fields.has("level")?intValue(fields,"level",p):1;
            if(separateGrade && fields.has("level")) { fields=fields.deepCopy(); fields.remove("level"); }
            var parameters=readParameters(type,fields,p,frozen);
            entries.add(separateGrade?new Entry(type,parameters,grade):new Entry(type,parameters));
        }
        return entries;
    }
    private static Parameters readParameters(Type t, JsonObject o, String p, boolean frozen) {
        if (t.side() == Side.CONDITION) return switch (t.name()) {
            case "powder", "volatile" -> {
                fields(o,p,"loss");
                yield new MaterialLoss(loss(object(o,"loss",p),p+".loss",false));
            }
            case "fragile" -> {
                fields(o,p,"max_velocity_change","damage_amount");
                yield new Fragile(number(o,"max_velocity_change",p),intValue(o,"damage_amount",p));
            }
            case "keep_upright", "cold_sensitive", "heat_sensitive", "light_sensitive", "requires_light" -> {
                String key = boundaryField(t);
                fields(o,p,key,"loss");
                double value = key.endsWith("light") ? intValue(o,key,p) : number(o,key,p);
                yield new Bound(value,null,loss(object(o,"loss",p),p+".loss",false));
            }
            case "keep_dry" -> {
                fields(o,p,"loss");
                yield new ExposureLoss(loss(object(o,"loss",p),p+".loss",false));
            }
            case "pressure_sensitive" -> {
                boolean altitude = !frozen || o.has("min_y") || o.has("max_y");
                String min = altitude ? "min_y" : "min_pressure", max = altitude ? "max_y" : "max_pressure";
                if(altitude) fields(o,p,min,max,"loss");
                else fields(o,p,min,max,"loss","preferred_target");
                yield new Pressure(optionalNumber(o,min,p),optionalNumber(o,max,p),optionalNumber(o,"preferred_target",p),
                    loss(object(o,"loss",p),p+".loss",false),altitude);
            }
            case "frozen_transport", "warm_transport" -> {
                fields(o,p,"budget_ticks","loss");
                yield new Timed(integer(o,"budget_ticks",p),loss(object(o,"loss",p),p+".loss",true));
            }
            default -> throw error(p,"Unimplemented parameter schema");
        };
        return switch (t.name()) {
            case "containment", "sealing" -> {
                fields(o,p,"level");
                int level = intValue(o,"level",p);
                TransportProperties.level(level,0,1);
                yield new Level(level);
            }
            case "orientation_control", "pressure_control", "thermal_control", "vacuum_insulation", "waterproof_body" -> {
                fields(o,p); yield new Flag();
            }
            case "cushioning" -> {
                fields(o,p,"velocity_change_bonus");
                yield new Scalar(number(o,"velocity_change_bonus",p));
            }
            case "light_blocking", "internal_lighting" -> {
                String key = t.name().equals("light_blocking") ? "reduction" : "max_light";
                fields(o,p,key); yield new Integral(intValue(o,key,p));
            }
            default -> throw error(p,"Unimplemented parameter schema");
        };
    }
    static void validateEntry(Entry e) {
        var t = e.type(); var p = e.parameters(); String name = t.name();
        Class<? extends Parameters> expected = t.side() == Side.CONDITION ? switch (name) {
            case "powder", "volatile" -> MaterialLoss.class;
            case "fragile" -> Fragile.class;
            case "keep_dry" -> ExposureLoss.class;
            case "frozen_transport", "warm_transport" -> Timed.class;
            case "pressure_sensitive" -> Pressure.class;
            default -> Bound.class;
        } : switch (name) {
            case "containment", "sealing" -> Level.class;
            case "cushioning" -> Scalar.class;
            case "light_blocking", "internal_lighting" -> Integral.class;
            default -> Flag.class;
        };
        if (!expected.isInstance(p)) throw new IllegalArgumentException(t.id()+": Wrong typed parameters");
        if (p instanceof Bound b && (b.preferred()!=null
            || name.equals("keep_upright") && (b.value()<0 || b.value()>180)
            || (name.equals("light_sensitive") || name.equals("requires_light")) && (b.value()<0 || b.value()>15 || b.value()!=Math.rint(b.value()))))
            throw new IllegalArgumentException(t.id()+": Invalid boundary");
        if (p instanceof Scalar scalar && scalar.value()<0) throw new IllegalArgumentException(t.id()+": Invalid response value");
    }
    static void validateConditions(List<Entry> entries) {
        Double min=null,max=null,lightMin=null,lightMax=null;
        for (var e:entries) {
            if (e.type().slots().contains("temperature.min")) min=((Bound)e.parameters()).value();
            if (e.type().slots().contains("temperature.max")) max=((Bound)e.parameters()).value();
            if (e.type().name().equals("requires_light")) lightMin=((Bound)e.parameters()).value();
            if (e.type().name().equals("light_sensitive")) lightMax=((Bound)e.parameters()).value();
            if (e.parameters() instanceof Pressure pressure) validateTarget(pressure.min(),pressure.max(),pressure.preferred());
        }
        validateTarget(min,max,null);
        validateTarget(lightMin,lightMax,null);
    }
    private static void validateTarget(Double min,Double max,Double preferred) {
        if(min!=null && max!=null && min>max) throw new IllegalArgumentException("Inverted combined safety range");
        if(preferred!=null && (min!=null && preferred<min || max!=null && preferred>max)) throw new IllegalArgumentException("Preferred target outside combined cargo safety range");
    }
    static TransportProperties compile(Conditions source) {
        var p=compileValues(source);
        return p.equals(TransportProperties.NONE)?p:new TransportProperties(p.direct(),p.conditions(),source);
    }
    static TransportProperties compileValues(Conditions source) {
        LevelLoss containment=null,sealing=null; Light light=null,minimumLight=null; Range temperature=null,pressure=null,tilt=null; Loss keepDry=null; Aging aging=null; Impact impact=null;
        Bound low=null,high=null;
        for(var e:source.entries()) {
            switch(e.type().name()) {
                case "powder" -> containment=new LevelLoss(TransportTypes.requiredLevel(e.type()),((MaterialLoss)e.parameters()).loss());
                case "volatile" -> sealing=new LevelLoss(1,((MaterialLoss)e.parameters()).loss());
                case "light_sensitive" -> { var b=(Bound)e.parameters(); light=new Light((int)b.value(),b.loss()); }
                case "requires_light" -> { var b=(Bound)e.parameters(); minimumLight=new Light((int)b.value(),b.loss()); }
                case "keep_dry" -> keepDry=((ExposureLoss)e.parameters()).loss();
                case "keep_upright" -> { var b=(Bound)e.parameters(); if(b.value()<180) tilt=new Range(null,b.value(),b.loss()); }
                case "fragile" -> { var f=(Fragile)e.parameters(); impact=new Impact(f.maximumVelocityChange(),f.damageAmount()); }
                case "frozen_transport", "warm_transport" -> { var timed=(Timed)e.parameters(); aging=new Aging(timed.budgetTicks(),Rates.CONSTANT,timed.loss()); }
                case "cold_sensitive" -> low=(Bound)e.parameters();
                case "heat_sensitive" -> high=(Bound)e.parameters();
                case "pressure_sensitive" -> { var p=(Pressure)e.parameters(); pressure=new Range(p.min(),p.max(),p.loss()); }
                default -> throw new IllegalStateException("Missing compiler for "+e.type().id());
            }
        }
        if(low!=null || high!=null) {
            temperature=new Range(low==null?null:low.value(),high==null?null:high.value(),low==null?high.loss():low.loss());
        }
        return new TransportProperties(new DirectRequirements(containment,sealing),
            new StateConditions(temperature,pressure,light,aging,null,impact,keepDry,minimumLight,tilt));
    }
    public record CompiledAbilities(TransportCapabilities capabilities, TransportCapabilities.ThermalControl thermalControl) {}
    static CompiledAbilities compile(Abilities source) {
        return new CompiledAbilities(new TransportCapabilities(source.integer("containment",0),
            source.integer("sealing",0),0,0,0,0,source),null);
    }
    private static String boundaryField(Type t) {
        return switch(t.name()) {
            case "keep_upright" -> "max_tilt_degrees";
            case "cold_sensitive" -> "min_temperature"; case "light_sensitive" -> "max_light";
            case "requires_light" -> "min_light"; default -> "max_temperature";
        };
    }
    private static String scalarField(Type t) {
        return switch(t.name()) { case "cushioning" -> "velocity_change_bonus"; default -> throw new IllegalArgumentException("Not a scalar ability"); };
    }
    public static JsonObject write(Conditions c) { return writeEntries(c.entries()); }
    public static JsonObject write(Abilities c) { return writeEntries(c.entries()); }
    private static JsonObject writeEntries(List<Entry> entries) {
        var o=new JsonObject(); for(var e:entries) o.add(e.type().id(),writeParameters(e)); return o;
    }
    private static JsonObject writeParameters(Entry e) {
        var o=new JsonObject(); var p=e.parameters();
        if(e.type().side()==Side.ABILITY && !(p instanceof Level)) o.addProperty("level",e.level());
        if(p instanceof MaterialLoss r) o.add("loss",writeLoss(r.loss(),false));
        else if(p instanceof ExposureLoss r) o.add("loss",writeLoss(r.loss(),false));
        else if(p instanceof Bound b) { o.addProperty(boundaryField(e.type()),b.value()); if(b.preferred()!=null) o.addProperty("preferred_target",b.preferred()); o.add("loss",writeLoss(b.loss(),false)); }
        else if(p instanceof Pressure r) {
            if(r.min()!=null) o.addProperty(r.altitude()?"min_y":"min_pressure",r.min());
            if(r.max()!=null) o.addProperty(r.altitude()?"max_y":"max_pressure",r.max());
            o.add("loss",writeLoss(r.loss(),false));
        } else if(p instanceof Timed timed) {
            o.addProperty("budget_ticks",timed.budgetTicks());
            o.add("loss",writeLoss(timed.loss(),true));
        } else if(p instanceof Fragile f) { o.addProperty("max_velocity_change",f.maximumVelocityChange()); o.addProperty("damage_amount",f.damageAmount()); }
        else if(p instanceof Level l) o.addProperty("level",l.value());
        else if(p instanceof Scalar s) o.addProperty(scalarField(e.type()),s.value());
        else if(p instanceof Integral i) o.addProperty(e.type().name().equals("light_blocking")?"reduction":"max_light",i.value());
        return o;
    }
}
