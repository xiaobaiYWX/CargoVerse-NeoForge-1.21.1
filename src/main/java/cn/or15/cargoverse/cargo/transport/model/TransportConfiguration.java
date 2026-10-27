package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.util.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportTypes.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportProperties.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportJson.*;

/** Authoring and freezing boundary: typed declarations compile into the ONE existing evaluator. */
public final class TransportConfiguration {
    private TransportConfiguration() {}
    /** Schema 3 is an explicit cutover, never a merge with previous inline requirements. */
    public static TransportProperties authoredProperties(JsonObject o, int schemaVersion, String path) {
        return checked(path, () -> {
            if(schemaVersion==3) {
                if(o.has("transport") || o.has("transport_requirements")) throw error(path,"Schema 3 uses only transport_conditions");
                return o.has("transport_conditions")?conditions(o.get("transport_conditions"),path+".transport_conditions").compile():TransportProperties.NONE;
            }
            if(o.has("transport_conditions")) throw error(path,"transport_conditions requires schema_version 3");
            if(schemaVersion==1 && o.has("transport") || schemaVersion==2 && o.has("transport_requirements"))
                throw error(path,"Transport fields do not match declared schema_version");
            if(o.has("transport") && o.get("transport").isJsonObject() && o.getAsJsonObject("transport").has("registered_conditions"))
                throw error(path,"registered_conditions is a frozen envelope field, not authoring syntax");
            return o.has("transport")?properties(o.get("transport"),path+".transport"):TransportProperties.NONE;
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
            case "fragments", "powder", "volatile" -> {
                fields(o,p,"loss");
                yield new MaterialLoss(loss(object(o,"loss",p),p+".loss",false));
            }
            case "fragile" -> {
                fields(o,p,"max_velocity_change","damage_amount");
                yield new Fragile(number(o,"max_velocity_change",p),intValue(o,"damage_amount",p));
            }
            case "keep_upright", "keep_dry", "frozen_transport", "cold_sensitive", "heat_sensitive", "light_sensitive", "requires_light" -> {
                String key = boundaryField(t); boolean preferred = acceptsPreferred(t);
                fields(o,p,preferred ? new String[]{key,"preferred_target","loss"} : new String[]{key,"loss"});
                double value = key.endsWith("light") ? intValue(o,key,p) : number(o,key,p);
                yield new Bound(value, optionalNumber(o,"preferred_target",p),loss(object(o,"loss",p),p+".loss",false));
            }
            case "pressure_sensitive" -> {
                fields(o,p,"min_pressure","max_pressure","preferred_target","loss");
                yield new Pressure(optionalNumber(o,"min_pressure",p),optionalNumber(o,"max_pressure",p),optionalNumber(o,"preferred_target",p),loss(object(o,"loss",p),p+".loss",false));
            }
            case "perishable" -> {
                fields(o,p,"budget_ticks","temperature_rates","preferred_temperature","loss");
                var curve = object(o,"temperature_rates",p); fields(curve,p+".temperature_rates","breakpoints","rates");
                yield new Perishable(new Aging(integer(o,"budget_ticks",p),new Rates(numbers(curve,"breakpoints",p),numbers(curve,"rates",p)),
                    loss(object(o,"loss",p),p+".loss",true)),optionalNumber(o,"preferred_temperature",p));
            }
            default -> throw error(p,"Unimplemented parameter schema");
        };
        return switch (t.name()) {
            case "containment", "sealing" -> { fields(o,p,"level"); yield new Level(intValue(o,"level",p)); }
            case "orientation_control" -> { fields(o,p); yield new Flag(); }
            case "cushioning", "vacuum_insulation", "pressure_resistance" -> {
                String key = scalarField(t); fields(o,p,key); yield new Scalar(number(o,key,p));
            }
            case "light_blocking", "internal_lighting" -> {
                String key = t.name().equals("light_blocking") ? "reduction" : "max_light";
                fields(o,p,key); yield new Integral(intValue(o,key,p));
            }
            case "thermal_control", "pressure_control", "humidity_control" -> {
                fields(o,p,"supported_modes","target_min","target_max","rate_per_second");
                var modes = new HashSet<String>();
                for (var mode : array(o,"supported_modes",p)) if (!modes.add(string(mode,p+".supported_modes"))) throw error(p,"Duplicate device direction");
                yield new Control(modes,number(o,"target_min",p),number(o,"target_max",p),number(o,"rate_per_second",p));
            }
            default -> throw error(p,"Unimplemented parameter schema");
        };
    }
    static void validateEntry(Entry e) {
        var t = e.type(); var p = e.parameters(); String name = t.name();
        Class<? extends Parameters> expected = t.side() == Side.CONDITION ? switch (name) {
            case "fragments", "powder", "volatile" -> MaterialLoss.class;
            case "fragile" -> Fragile.class; case "perishable" -> Perishable.class; case "pressure_sensitive" -> Pressure.class;
            default -> Bound.class;
        } : switch (name) {
            case "containment", "sealing" -> Level.class; case "orientation_control" -> Flag.class;
            case "cushioning", "vacuum_insulation", "pressure_resistance" -> Scalar.class;
            case "light_blocking", "internal_lighting" -> Integral.class; default -> Control.class;
        };
        if (!expected.isInstance(p)) throw new IllegalArgumentException(t.id()+": Wrong typed parameters");
        if (p instanceof Bound b) {
            if (name.equals("keep_upright") && (b.value()<0 || b.value()>180)
                || name.equals("keep_dry") && (b.value()<0 || b.value()>100)
                || (name.equals("light_sensitive") || name.equals("requires_light")) && (b.value()<0 || b.value()>15 || b.value()!=Math.rint(b.value())))
                throw new IllegalArgumentException(t.id()+": Boundary outside physical domain");
            if (!acceptsPreferred(t) && b.preferred()!=null) throw new IllegalArgumentException(t.id()+": No preferred target parameter");
            if (name.equals("keep_dry") && b.preferred()!=null && b.preferred()<0) throw new IllegalArgumentException("Negative preferred humidity");
        }
        if (p instanceof Scalar s && (s.value()<0 || name.equals("vacuum_insulation") && s.value()<=0))
            throw new IllegalArgumentException(t.id()+": Invalid response value");
        if (p instanceof Control c) {
            Set<String> allowed = switch(name) {
                case "thermal_control" -> Set.of("cooling","heating");
                case "pressure_control" -> Set.of("pressurizing","depressurizing");
                default -> Set.of("dehumidifying","humidifying");
            };
            if (!allowed.containsAll(c.directions()) || name.equals("pressure_control") && c.minimum()<0
                || name.equals("humidity_control") && (c.minimum()<0 || c.maximum()>100))
                throw new IllegalArgumentException(t.id()+": Invalid support directions/range (automatic is a runtime mode)");
        }
    }
    static void validateConditions(List<Entry> entries) {
        Double min=null,max=null,preferred=null;
        Double lightMin=null,lightMax=null;
        for (var e:entries) {
            var p=e.parameters();
            if(e.type().slots().contains("temperature.min")) min=((Bound)p).value();
            if(e.type().slots().contains("temperature.max")) max=((Bound)p).value();
            if(e.type().name().equals("requires_light")) lightMin=((Bound)p).value();
            if(e.type().name().equals("light_sensitive")) lightMax=((Bound)p).value();
            Double target=p instanceof Perishable a?a.preferred()
                :p instanceof Bound b && e.type().slots().stream().anyMatch(s->s.startsWith("temperature.")) ? b.preferred() : null;
            if(target!=null) {
                if(preferred!=null && !preferred.equals(target)) throw new IllegalArgumentException("Conflicting temperature preferred targets");
                preferred=target;
            }
            if(p instanceof Pressure r) validateTarget(r.min(),r.max(),r.preferred());
            if(p instanceof Bound b && e.type().name().equals("keep_dry")) validateTarget(0.0,b.value(),b.preferred());
        }
        validateTarget(min,max,preferred);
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
        LevelLoss containment=null,sealing=null; Light light=null,minimumLight=null; Range temperature=null,pressure=null,humidity=null,tilt=null; Aging aging=null; Impact impact=null;
        Bound low=null,high=null;
        for(var e:source.entries()) {
            switch(e.type().name()) {
                case "fragments", "powder" -> containment=new LevelLoss(TransportTypes.requiredLevel(e.type()),((MaterialLoss)e.parameters()).loss());
                case "volatile" -> sealing=new LevelLoss(2,((MaterialLoss)e.parameters()).loss());
                case "light_sensitive" -> { var b=(Bound)e.parameters(); light=new Light((int)b.value(),b.loss()); }
                case "requires_light" -> { var b=(Bound)e.parameters(); minimumLight=new Light((int)b.value(),b.loss()); }
                case "keep_dry" -> { var b=(Bound)e.parameters(); humidity=new Range(null,b.value(),b.loss()); }
                case "keep_upright" -> { var b=(Bound)e.parameters(); if(b.value()<180) tilt=new Range(null,b.value(),b.loss()); }
                case "fragile" -> { var f=(Fragile)e.parameters(); impact=new Impact(f.maximumVelocityChange(),f.damageAmount()); }
                case "perishable" -> aging=((Perishable)e.parameters()).aging();
                case "cold_sensitive" -> low=(Bound)e.parameters();
                case "heat_sensitive", "frozen_transport" -> high=(Bound)e.parameters();
                case "pressure_sensitive" -> { var p=(Pressure)e.parameters(); pressure=new Range(p.min(),p.max(),p.loss()); }
                default -> throw new IllegalStateException("Missing compiler for "+e.type().id());
            }
        }
        if(low!=null || high!=null) {
            temperature=new Range(low==null?null:low.value(),high==null?null:high.value(),low==null?high.loss():low.loss());
        }
        return new TransportProperties(new DirectRequirements(containment,sealing),
            new StateConditions(temperature,pressure,light,aging,null,impact,humidity,minimumLight,tilt));
    }
    public record CompiledAbilities(TransportCapabilities capabilities, TransportCapabilities.ThermalControl thermalControl) {}
    static CompiledAbilities compile(Abilities source) {
        TransportCapabilities.ThermalControl thermal=null;
        var device=source.get("thermal_control");
        if(device!=null) {
            var c=(Control)device.parameters(); var modes=EnumSet.noneOf(TransportCapabilities.Mode.class);
            if(c.directions().contains("cooling")) modes.add(TransportCapabilities.Mode.COOLING);
            if(c.directions().contains("heating")) modes.add(TransportCapabilities.Mode.HEATING);
            thermal=new TransportCapabilities.ThermalControl(modes,c.minimum(),c.maximum(),new TransportCapabilities.Settings(TransportCapabilities.Mode.AUTOMATIC,c.minimum()));
        }
        return new CompiledAbilities(new TransportCapabilities(source.integer("containment",0),source.integer("sealing",0),0,0,0,0,0,source),thermal);
    }
    private static boolean acceptsPreferred(Type type) {
        return Set.of("keep_dry","frozen_transport","cold_sensitive","heat_sensitive").contains(type.name());
    }
    private static String boundaryField(Type t) {
        return switch(t.name()) {
            case "keep_upright" -> "max_tilt_degrees"; case "keep_dry" -> "max_humidity";
            case "cold_sensitive" -> "min_temperature"; case "light_sensitive" -> "max_light";
            case "requires_light" -> "min_light"; default -> "max_temperature";
        };
    }
    private static String scalarField(Type t) {
        return switch(t.name()) { case "cushioning" -> "velocity_change_bonus"; case "vacuum_insulation" -> "exchange_time_seconds"; default -> "max_difference"; };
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
        else if(p instanceof Bound b) { o.addProperty(boundaryField(e.type()),b.value()); if(b.preferred()!=null) o.addProperty("preferred_target",b.preferred()); o.add("loss",writeLoss(b.loss(),false)); }
        else if(p instanceof Pressure r) {
            if(r.min()!=null) o.addProperty("min_pressure",r.min()); if(r.max()!=null) o.addProperty("max_pressure",r.max());
            if(r.preferred()!=null) o.addProperty("preferred_target",r.preferred()); o.add("loss",writeLoss(r.loss(),false));
        } else if(p instanceof Perishable a) {
            o.addProperty("budget_ticks",a.aging().budgetTicks()); var curve=new JsonObject();
            curve.add("breakpoints",list(a.aging().temperatureRates().breakpoints())); curve.add("rates",list(a.aging().temperatureRates().rates()));
            o.add("temperature_rates",curve); if(a.preferred()!=null) o.addProperty("preferred_temperature",a.preferred()); o.add("loss",writeLoss(a.aging().loss(),true));
        } else if(p instanceof Fragile f) { o.addProperty("max_velocity_change",f.maximumVelocityChange()); o.addProperty("damage_amount",f.damageAmount()); }
        else if(p instanceof Level l) o.addProperty("level",l.value());
        else if(p instanceof Scalar s) o.addProperty(scalarField(e.type()),s.value());
        else if(p instanceof Integral i) o.addProperty(e.type().name().equals("light_blocking")?"reduction":"max_light",i.value());
        else if(p instanceof Control c) {
            var modes=new JsonArray(); c.directions().stream().sorted().forEach(modes::add); o.add("supported_modes",modes);
            o.addProperty("target_min",c.minimum()); o.addProperty("target_max",c.maximum()); o.addProperty("rate_per_second",c.rate());
        }
        return o;
    }
}
