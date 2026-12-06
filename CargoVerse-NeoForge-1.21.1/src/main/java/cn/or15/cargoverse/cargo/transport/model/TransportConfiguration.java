package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.util.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportTypes.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportProperties.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportJson.*;

/** Authoring and freezing boundary: typed declarations compile into the ONE existing evaluator. */
public final class TransportConfiguration {
    private TransportConfiguration() {}
    /** Authored and frozen declarations use the same parameter schema. */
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
        return checked(path, () -> new Conditions(read(json, Side.CONDITION, path)));
    }
    public static Abilities abilities(JsonElement json, String path) {
        return checked(path, () -> new Abilities(read(json, Side.ABILITY, path)));
    }
    private static List<Entry> read(JsonElement json, Side side, String path) {
        var o = requireObject(json, path); var entries = new ArrayList<Entry>();
        for (var e : o.entrySet()) {
            var type = TransportTypes.require(side, e.getKey());
            String p=path+"."+e.getKey();
            var fields=requireObject(e.getValue(),p);
            boolean separateGrade=side==Side.ABILITY && !type.name().equals("containment") && !type.name().equals("sealing");
            int grade=separateGrade && fields.has("level")?intValue(fields,"level",p):1;
            if(separateGrade && fields.has("level")) { fields=fields.deepCopy(); fields.remove("level"); }
            var parameters=readParameters(type,fields,p);
            entries.add(separateGrade?new Entry(type,parameters,grade):new Entry(type,parameters));
        }
        return entries;
    }
    private static Parameters readParameters(Type t, JsonObject o, String p) {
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
                yield new Bound(value, loss(object(o,"loss",p),p+".loss",false));
            }
            case "keep_dry", "frozen_transport", "warm_transport" -> {
                fields(o,p,"loss");
                yield new ExposureLoss(loss(object(o,"loss",p),p+".loss",false));
            }
            case "pressure_sensitive" -> {
                fields(o,p,"min_y","max_y","loss");
                yield new Pressure(optionalNumber(o,"min_y",p),optionalNumber(o,"max_y",p),
                    loss(object(o,"loss",p),p+".loss",false));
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
            case "keep_dry", "frozen_transport", "warm_transport" -> ExposureLoss.class;
            case "pressure_sensitive" -> Pressure.class;
            default -> Bound.class;
        } : switch (name) {
            case "containment", "sealing" -> Level.class;
            case "cushioning" -> Scalar.class;
            case "light_blocking", "internal_lighting" -> Integral.class;
            default -> Flag.class;
        };
        if (!expected.isInstance(p)) throw new IllegalArgumentException(t.id()+": Wrong typed parameters");
        if (p instanceof Bound b && (name.equals("keep_upright") && (b.value()<0 || b.value()>180)
            || (name.equals("light_sensitive") || name.equals("requires_light")) && (b.value()<0 || b.value()>15 || b.value()!=Math.rint(b.value()))))
            throw new IllegalArgumentException(t.id()+": Invalid boundary");
        if (p instanceof Scalar scalar && scalar.value()<0) throw new IllegalArgumentException(t.id()+": Invalid response value");
    }
    static TransportProperties compile(Conditions source) {
        var p=compileValues(source);
        return p.equals(TransportProperties.NONE)?p:new TransportProperties(p.direct(),p.conditions(),source);
    }
    static TransportProperties compileValues(Conditions source) {
        LevelLoss containment=null,sealing=null; Light light=null,minimumLight=null; Range pressure=null,tilt=null;
        Loss keepDry=null,frozen=null,warm=null; Impact impact=null; Bound low=null,high=null;
        for(var e:source.entries()) {
            switch(e.type().name()) {
                case "powder" -> containment=new LevelLoss(TransportTypes.requiredLevel(e.type()),((MaterialLoss)e.parameters()).loss());
                case "volatile" -> sealing=new LevelLoss(1,((MaterialLoss)e.parameters()).loss());
                case "light_sensitive" -> { var b=(Bound)e.parameters(); light=new Light((int)b.value(),b.loss()); }
                case "requires_light" -> { var b=(Bound)e.parameters(); minimumLight=new Light((int)b.value(),b.loss()); }
                case "keep_dry" -> keepDry=((ExposureLoss)e.parameters()).loss();
                case "keep_upright" -> { var b=(Bound)e.parameters(); if(b.value()<180) tilt=new Range(null,b.value(),b.loss()); }
                case "fragile" -> { var f=(Fragile)e.parameters(); impact=new Impact(f.maximumVelocityChange(),f.damageAmount()); }
                case "frozen_transport" -> frozen=((ExposureLoss)e.parameters()).loss();
                case "warm_transport" -> warm=((ExposureLoss)e.parameters()).loss();
                case "cold_sensitive" -> low=(Bound)e.parameters();
                case "heat_sensitive" -> high=(Bound)e.parameters();
                case "pressure_sensitive" -> { var p=(Pressure)e.parameters(); pressure=new Range(p.min(),p.max(),p.loss()); }
                default -> throw new IllegalStateException("Missing compiler for "+e.type().id());
            }
        }
        return new TransportProperties(new DirectRequirements(containment,sealing),
            new StateConditions(null,pressure,light,null,null,impact,keepDry,minimumLight,tilt,low,high,frozen,warm));
    }
    public record CompiledAbilities(TransportCapabilities capabilities, TransportCapabilities.ThermalControl thermalControl) {}
    static CompiledAbilities compile(Abilities source) {
        if (source.entries().isEmpty()) return new CompiledAbilities(TransportCapabilities.NONE, null);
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
        else if(p instanceof Bound b) {
            o.addProperty(boundaryField(e.type()),b.value());
            o.add("loss",writeLoss(b.loss(),false));
        }
        else if(p instanceof Pressure r) {
            if(r.min()!=null) o.addProperty("min_y",r.min());
            if(r.max()!=null) o.addProperty("max_y",r.max());
            o.add("loss",writeLoss(r.loss(),false));
        } else if(p instanceof Fragile f) { o.addProperty("max_velocity_change",f.maximumVelocityChange()); o.addProperty("damage_amount",f.damageAmount()); }
        else if(p instanceof Level l) o.addProperty("level",l.value());
        else if(p instanceof Scalar s) o.addProperty(scalarField(e.type()),s.value());
        else if(p instanceof Integral i) o.addProperty(e.type().name().equals("light_blocking")?"reduction":"max_light",i.value());
        return o;
    }
}
