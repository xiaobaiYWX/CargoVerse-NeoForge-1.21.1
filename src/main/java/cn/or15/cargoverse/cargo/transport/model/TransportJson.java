package cn.or15.cargoverse.cargo.transport.model;

import com.google.gson.*;
import java.math.BigDecimal;
import java.util.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportProperties.*;
import static cn.or15.cargoverse.cargo.transport.model.TransportCapabilities.*;

/** Strict, versioned transport-only author/save codec shared by native contents and live definitions. */
public final class TransportJson {
    private TransportJson() {}
    /** Author shorthand only: numeric zero disables an entire group, never an inner physical boundary. */
    public static TransportProperties properties(JsonElement json, String path) {
        return disabled(json) ? TransportProperties.NONE : properties(requireObject(json,path),path);
    }
    private static boolean disabled(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
            && numeric(value,"disabled transport group") == 0;
    }
    private static JsonObject demand(JsonObject parent,String key,String path) {
        if (!parent.has(key) || disabled(parent.get(key))) return null;
        return object(parent,key,path);
    }
    public static TransportProperties properties(JsonObject json, String path) {
        return checked(path, () -> {
            if (json.has("registered_conditions")) {
                fields(json,path,"registered_conditions");
                return TransportConfiguration.frozenConditions(json.get("registered_conditions"),path+".registered_conditions").compile();
            }
            fields(json, path, "containment", "sealing", "impact", "water_exposure", "light_exposure", "temperature", "pressure", "aging");
            var impact = demand(json, "impact", path);
            if (impact != null) fields(impact, path + ".impact", "max_velocity_change", "damage_amount");
            var water = demand(json, "water_exposure", path);
            if (water != null) fields(water, path + ".water_exposure", "loss");
            var light = demand(json, "light_exposure", path);
            if (light != null) fields(light, path + ".light_exposure", "max", "loss");
            if (light != null && intValue(light,"max",path+".light_exposure") == 15) light = null;
            var aging = demand(json, "aging", path);
            Aging a = null;
            if (aging != null) {
                String p = path + ".aging";
                fields(aging, p, "budget_ticks", "temperature_rates", "loss");
                var curve = object(aging, "temperature_rates", p);
                fields(curve, p + ".temperature_rates", "breakpoints", "rates");
                a = new Aging(integer(aging, "budget_ticks", p),
                    new Rates(numbers(curve, "breakpoints", p), numbers(curve, "rates", p)),
                    loss(object(aging, "loss", p), p + ".loss", true));
            }
            return new TransportProperties(levelLoss(json, "containment", path), levelLoss(json, "sealing", path),
                impact == null ? null : new Impact(number(impact, "max_velocity_change", path + ".impact"), intValue(impact, "damage_amount", path + ".impact")),
                water == null ? null : loss(object(water, "loss", path + ".water_exposure"), path + ".water_exposure.loss", false),
                light == null ? null : new Light(intValue(light, "max", path + ".light_exposure"), loss(object(light, "loss", path + ".light_exposure"), path + ".light_exposure.loss", false)),
                range(json, "temperature", path), range(json, "pressure", path), a);
        });
    }
    private static LevelLoss levelLoss(JsonObject parent, String name, String path) {
        JsonObject o = demand(parent, name, path); if (o == null) return null;
        String p = path + "." + name; fields(o, p, "required_level", "loss");
        int level = o.has("required_level") ? intValue(o,"required_level",p) : 0;
        if (level == 0) return null;
        return new LevelLoss(level, loss(object(o, "loss", p), p + ".loss", false));
    }
    private static Range range(JsonObject parent, String name, String path) {
        JsonObject o = demand(parent, name, path); if (o == null) return null;
        String p = path + "." + name; fields(o, p, "min", "max", "loss");
        var result=new Range(optionalNumber(o, "min", p), optionalNumber(o, "max", p), loss(object(o, "loss", p), p + ".loss", false));
        if(name.equals("pressure") && (result.min()!=null && result.min()<0 || result.max()!=null && result.max()<0))
            throw error(p,"Negative pressure");
        return result;
    }
    static Loss loss(JsonObject o, String path, boolean aging) {
        if (aging) fields(o, path, "interval_ticks", "amount"); else fields(o, path, "grace_ticks", "interval_ticks", "amount");
        return new Loss(aging ? 0 : integer(o, "grace_ticks", path), integer(o, "interval_ticks", path), intValue(o, "amount", path));
    }
    private static final String[] CAPABILITY_FIELDS = {"containment_level", "sealing_level", "cushioning_level", "insulation_level", "thermal_control_level", "light_blocking_level"};
    public record ParsedCapabilities(TransportCapabilities value, Set<String> omittedFields) {
        public ParsedCapabilities { omittedFields = Set.copyOf(omittedFields); }
    }
    /** Addon omissions are explicit diagnostics, not silently invisible defaults. */
    public static ParsedCapabilities capabilities(JsonObject json, String path) {
        return checked(path, () -> {
            fields(json, path, CAPABILITY_FIELDS); int[] v = new int[CAPABILITY_FIELDS.length]; Set<String> omitted = new LinkedHashSet<>();
            for (int i = 0; i < v.length; i++) if (json.has(CAPABILITY_FIELDS[i])) v[i] = intValue(json, CAPABILITY_FIELDS[i], path); else omitted.add(CAPABILITY_FIELDS[i]);
            return new ParsedCapabilities(new TransportCapabilities(v[0], v[1], v[2], v[3], v[4], v[5]), omitted);
        });
    }
    public static ThermalControl thermalControl(JsonObject o, String path) {
        return checked(path, () -> {
            fields(o, path, "supported_modes", "target_min", "target_max", "default_mode", "default_target");
            Set<Mode> supported = EnumSet.noneOf(Mode.class);
            for (JsonElement element : array(o, "supported_modes", path)) {
                Mode mode = mode(string(element, path + ".supported_modes"), path);
                if (!supported.add(mode)) throw error(path, "Duplicate thermal mode");
            }
            return new ThermalControl(supported, number(o, "target_min", path), number(o, "target_max", path),
                new Settings(o.has("default_mode") ? mode(text(o, "default_mode", path), path) : Mode.OFF, number(o, "default_target", path)));
        });
    }

    public static JsonObject writeProperties(TransportProperties p) {
        JsonObject o = new JsonObject();
        if(p.declarations()!=null) { o.add("registered_conditions",TransportConfiguration.write(p.declarations())); return o; }
        if (p.containment() != null) o.add("containment", writeLevel(p.containment()));
        if (p.sealing() != null) o.add("sealing", writeLevel(p.sealing()));
        if (p.impact() != null) { var i = new JsonObject(); i.addProperty("max_velocity_change", p.impact().tolerance()); i.addProperty("damage_amount", p.impact().damageAmount()); o.add("impact", i); }
        if (p.waterExposure() != null) { var w = new JsonObject(); w.add("loss", writeLoss(p.waterExposure(), false)); o.add("water_exposure", w); }
        if (p.lightExposure() != null) { var l = new JsonObject(); l.addProperty("max", p.lightExposure().max()); l.add("loss", writeLoss(p.lightExposure().loss(), false)); o.add("light_exposure", l); }
        if (p.temperature() != null) o.add("temperature", writeRange(p.temperature()));
        if (p.pressure() != null) o.add("pressure", writeRange(p.pressure()));
        if (p.aging() != null) {
            var a = new JsonObject(); a.addProperty("budget_ticks", p.aging().budgetTicks());
            var curve = new JsonObject(); curve.add("breakpoints", list(p.aging().temperatureRates().breakpoints())); curve.add("rates", list(p.aging().temperatureRates().rates()));
            a.add("temperature_rates", curve); a.add("loss", writeLoss(p.aging().loss(), true)); o.add("aging", a);
        }
        return o;
    }
    private static JsonObject writeLevel(LevelLoss l) { var o = new JsonObject(); o.addProperty("required_level", l.requiredLevel()); o.add("loss", writeLoss(l.loss(), false)); return o; }
    private static JsonObject writeRange(Range r) {
        var o = new JsonObject(); if (r.min() != null) o.addProperty("min", r.min()); if (r.max() != null) o.addProperty("max", r.max()); o.add("loss", writeLoss(r.loss(), false)); return o;
    }
    static JsonObject writeLoss(Loss l, boolean aging) {
        var o = new JsonObject(); if (!aging) o.addProperty("grace_ticks", l.graceTicks()); o.addProperty("interval_ticks", l.intervalTicks()); o.addProperty("amount", l.amount()); return o;
    }
    private static JsonObject writeCapabilities(TransportCapabilities c) {
        int[] v = {c.containmentLevel(), c.sealingLevel(), c.cushioningLevel(), c.insulationLevel(), c.thermalControlLevel(), c.lightBlockingLevel()};
        var o = new JsonObject(); for (int i = 0; i < v.length; i++) o.addProperty(CAPABILITY_FIELDS[i], v[i]); return o;
    }
    private static JsonObject writeControl(ThermalControl c) {
        var o = new JsonObject(); var modes = new JsonArray(); c.supportedModes().stream().sorted().forEach(m -> modes.add(m.name().toLowerCase(Locale.ROOT)));
        o.add("supported_modes", modes); o.addProperty("target_min", c.targetMin()); o.addProperty("target_max", c.targetMax());
        o.addProperty("default_mode", c.defaults().mode().name().toLowerCase(Locale.ROOT)); o.addProperty("default_target", c.defaults().target()); return o;
    }
    public static JsonObject writeSnapshot(TransportSnapshot snapshot) {
        var o = new JsonObject(); o.addProperty("format_version", 6); o.addProperty("semantics_version", snapshot.semanticsVersion());
        o.add("transport", writeProperties(snapshot.properties()));
        if(snapshot.capabilities().declarations()!=null) o.add("abilities",TransportConfiguration.write(snapshot.capabilities().declarations()));
        else {
            o.add("transport_capabilities", writeCapabilities(snapshot.capabilities()));
            if (snapshot.thermalControl() != null) o.add("thermal_control", writeControl(snapshot.thermalControl()));
        }
        o.add("calibration", writeCalibration(snapshot.calibration())); return o;
    }
    private static JsonObject writeCalibration(TransportCalibration c) {
        var o = new JsonObject(); o.addProperty("version", c.version());
        o.add("velocity_change_bonus", list(c.velocityChangeBonus())); o.add("thermal_tau_ticks", list(c.thermalTauTicks()));
        o.add("thermal_speed_per_second", list(c.thermalSpeedPerSecond())); o.add("light_reduction", list(c.lightReduction()));
        var e = c.environment(); var env = new JsonObject();
        String[] fields = {"base", "biome_scale", "biome_min", "biome_max", "solar_gain", "contact_heat"};
        double[] values = {e.base(), e.biomeScale(), e.biomeMin(), e.biomeMax(), e.solarGain(), e.contactHeat()};
        for (int i = 0; i < fields.length; i++) env.addProperty(fields[i], values[i]);
        var overrides = new JsonObject(); e.dimensionBases().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> overrides.addProperty(entry.getKey(), entry.getValue()));
        env.add("dimension_bases", overrides); o.add("environment", env);
        var exchange=new JsonObject();
        exchange.add("pressure_half_life_ticks",list(c.exchange().pressureHalfLifeTicks()));
        exchange.add("humidity_half_life_ticks",list(c.exchange().humidityHalfLifeTicks()));
        exchange.add("containment_thermal_multipliers",list(c.exchange().containmentThermalMultipliers()));
        o.add("exchange",exchange);
        var motion=new JsonObject(); motion.addProperty("sample_interval_ticks",c.motion().sampleIntervalTicks());
        o.add("motion",motion); return o;
    }
    public static TransportSnapshot snapshot(JsonObject o, String path) {
        return checked(path, () -> {
            fields(o, path, "format_version", "semantics_version", "transport", "transport_capabilities", "thermal_control", "calibration", "abilities");
            if(integer(o,"format_version",path)!=6) throw error(path,"Unsupported transport snapshot format");
            if(o.has("abilities")) {
                if(o.has("transport_capabilities") || o.has("thermal_control")) throw error(path,"Choose abilities OR legacy capability fields, not both");
                var compiled=TransportConfiguration.frozenAbilities(o.get("abilities"),path+".abilities").compile();
                return new TransportSnapshot(intValue(o,"semantics_version",path),properties(object(o,"transport",path),path+".transport"),
                    compiled.capabilities(),compiled.thermalControl(),calibration(object(o,"calibration",path),path+".calibration"));
            }
            var parsed = capabilities(object(o, "transport_capabilities", path), path + ".transport_capabilities");
            if (!parsed.omittedFields().isEmpty()) throw error(path, "Saved capabilities cannot omit fields");
            return new TransportSnapshot(intValue(o, "semantics_version", path), properties(object(o, "transport", path), path + ".transport"),
                parsed.value(), o.has("thermal_control") ? thermalControl(object(o, "thermal_control", path), path + ".thermal_control") : null,
                calibration(object(o, "calibration", path), path + ".calibration"));
        });
    }
    private static TransportCalibration calibration(JsonObject o, String path) {
        fields(o, path, "version", "velocity_change_bonus", "thermal_tau_ticks", "thermal_speed_per_second", "light_reduction", "environment", "motion", "exchange");
        var exchange=object(o,"exchange",path);
        fields(exchange,path+".exchange","pressure_half_life_ticks","humidity_half_life_ticks","containment_thermal_multipliers");
        var e = object(o, "environment", path); var motion = object(o, "motion", path);
        fields(e, path + ".environment", "base", "biome_scale", "biome_min", "biome_max", "solar_gain", "contact_heat", "dimension_bases");
        fields(motion,path+".motion","sample_interval_ticks");
        List<Integer> light = new ArrayList<>(); for (JsonElement element : array(o, "light_reduction", path)) light.add(Math.toIntExact(exact(element, path + ".light_reduction")));
        Map<String, Double> dimensionBases = new HashMap<>();
        object(e, "dimension_bases", path + ".environment").entrySet().forEach(entry -> dimensionBases.put(entry.getKey(), numeric(entry.getValue(), path + ".environment.dimension_bases." + entry.getKey())));
        return new TransportCalibration(text(o, "version", path), numbers(o, "velocity_change_bonus", path), numbers(o, "thermal_tau_ticks", path),
            numbers(o, "thermal_speed_per_second", path), light,
            new TransportCalibration.Environment(number(e, "base", path), number(e, "biome_scale", path), number(e, "biome_min", path), number(e, "biome_max", path), number(e, "solar_gain", path), number(e, "contact_heat", path), dimensionBases),
            new TransportCalibration.Motion(intValue(motion,"sample_interval_ticks",path)),
            new TransportCalibration.Exchange(numbers(exchange,"pressure_half_life_ticks",path),numbers(exchange,"humidity_half_life_ticks",path),numbers(exchange,"containment_thermal_multipliers",path)));
    }

    public static JsonObject writeState(TransportState state) {
        var o = new JsonObject(); o.addProperty("format_version", 6);
        o.addProperty("effective_age_ticks", state.effectiveAgeTicks());
        o.addProperty("impact_sequence", state.impactSequence()); o.addProperty("impact_settled", state.impactSettled());
        var counters = new JsonObject(); state.violationTimers().forEach((factor, counter) -> {
            var c = new JsonObject(); c.addProperty("grace_remaining", counter.graceRemaining()); c.addProperty("remainder_ticks", counter.remainderTicks());
            counters.add(factor.name().toLowerCase(Locale.ROOT), c);
        }); o.add("exposure_ticks", counters); // Retain the saved field name for compatibility.
        // Light/mechanics are transient. No motion/observation baseline may survive a restart.
        return o;
    }
    public static TransportState state(JsonObject o, TransportSnapshot snapshot, String path) {
        return checked(path, () -> {
            fields(o, path, "format_version", "internal_temperature", "internal_pressure", "internal_humidity", "effective_age_ticks", "impact_sequence", "impact_settled", "exposure_ticks");
            long format=integer(o,"format_version",path);
            if (format < 3 || format > 6) throw error(path,"Unsupported transport state save format");
            double elapsed = number(o,"effective_age_ticks",path);
            if (elapsed < 0) throw error(path,"Negative effective age");
            var properties = snapshot.properties();
            Map<TransportState.Factor, TransportState.ViolationTimer> counters = new EnumMap<>(TransportState.Factor.class);
            var source = object(o, "exposure_ticks", path);
            for (var entry : source.entrySet()) {
                var factor = restoredFactor(entry.getKey(),format,properties,path);
                var c = requireObject(entry.getValue(), path); fields(c, path, "grace_remaining", "remainder_ticks");
                var counter = new TransportState.ViolationTimer(number(c, "grace_remaining", path), number(c, "remainder_ticks", path));
                Loss rule = lossFor(properties, factor);
                if (format == 3 && rule == null) {
                    if (factor == TransportState.Factor.CONTAINMENT) continue; // retired fragments
                    if (factor == TransportState.Factor.TEMPERATURE_UPPER && properties.frozenExposure()!=null) {
                        if (elapsed>0) continue; // An old spoilage counter carries the same shipment's progress.
                        factor=TransportState.Factor.FROZEN_EXPOSURE;
                        rule=properties.frozenExposure();
                        counter=new TransportState.ViolationTimer(Math.min(counter.graceRemaining(),rule.graceTicks()),counter.remainderTicks());
                    }
                }
                if (rule == null) throw error(path, "Counter without a material property: " + factor);
                counter.advance(0, rule, 0); counters.put(factor, counter);
            }
            if (format<6 && (properties.frozenExposure()!=null || properties.warmExposure()!=null)) {
                // Format 4 stored one counter when both conditions used identical schedules.
                if (format==4 && properties.warmExposure()!=null && counters.containsKey(TransportState.Factor.FROZEN_EXPOSURE))
                    counters.putIfAbsent(TransportState.Factor.WARM_EXPOSURE,counters.get(TransportState.Factor.FROZEN_EXPOSURE));
                if (elapsed>0) {
                    restoreThermalProgress(counters,TransportState.Factor.FROZEN_EXPOSURE,properties.frozenExposure(),elapsed);
                    restoreThermalProgress(counters,TransportState.Factor.WARM_EXPOSURE,properties.warmExposure(),elapsed);
                }
                elapsed=0;
            }
            var result = new TransportState(TransportInteriorState.UNKNOWN,elapsed,counters,integer(o,"impact_sequence",path),bool(o,"impact_settled",path),null);
            if (properties.aging() == null && elapsed != 0 || properties.impact() == null && result.impactSequence() != 0)
                throw error(path, "Saved state does not match frozen rules");
            return result;
        });
    }
    private static TransportState.Factor restoredFactor(String key,long format,TransportProperties properties,String path) {
        if(format<6) {
            if(key.equals("aging")) {
                if(properties.frozenExposure()!=null) return TransportState.Factor.FROZEN_EXPOSURE;
                if(properties.warmExposure()!=null) return TransportState.Factor.WARM_EXPOSURE;
            }
            if(key.equals("warm_aging")) return TransportState.Factor.WARM_EXPOSURE;
        }
        var factor=TransportState.Factor.valueOf(key.toUpperCase(Locale.ROOT));
        if(!key.equals(factor.name().toLowerCase(Locale.ROOT))) throw error(path,"Non-canonical exposure key");
        return factor;
    }
    private static void restoreThermalProgress(Map<TransportState.Factor, TransportState.ViolationTimer> counters,
                                               TransportState.Factor factor,Loss loss,double elapsed) {
        if(loss!=null) counters.computeIfAbsent(factor,ignored->TransportState.ViolationTimer.start(loss).advance(elapsed,loss,0).timer());
    }
    static Loss lossFor(TransportProperties p, TransportState.Factor f) {
        return switch (f) {
            case CONTAINMENT -> p.containment() == null ? null : p.containment().loss();
            case SEALING -> p.sealing() == null ? null : p.sealing().loss();
            case WATER -> p.waterExposure(); case LIGHT -> p.lightExposure() == null ? null : p.lightExposure().loss();
            case TEMPERATURE -> p.temperature()==null?null:p.temperature().loss();
            case TEMPERATURE_LOWER -> p.coldLimit()==null?null:p.coldLimit().loss();
            case TEMPERATURE_UPPER -> p.heatLimit()==null?null:p.heatLimit().loss();
            case PRESSURE -> p.pressure() == null ? null : p.pressure().loss();
            case HUMIDITY -> p.keepDry();
            case LIGHT_LOWER -> p.minimumLight()==null?null:p.minimumLight().loss();
            case TILT -> p.tilt()==null?null:p.tilt().loss();
            case AGING -> p.aging()==null?null:p.aging().schedule();
            case FROZEN_EXPOSURE -> p.frozenExposure();
            case WARM_EXPOSURE -> p.warmExposure();
            case IMPACT -> null;
        };
    }
    /** Caller can retain the EXACT raw envelope, including unknown fields/versions, rather than emptying cargo. */
    public record Restore<T>(T value, JsonObject raw, String error) {
        public Restore { raw = raw.deepCopy(); }
        @Override public JsonObject raw() { return raw.deepCopy(); }
        public boolean quarantined() { return value == null; }
    }
    public static Restore<TransportSnapshot> restoreSnapshot(JsonObject raw, String path) { return restore(raw, () -> snapshot(raw, path)); }
    public static Restore<TransportState> restoreState(JsonObject raw, TransportSnapshot snapshot, String path) { return restore(raw, () -> state(raw, snapshot, path)); }
    public static JsonObject writeSession(TransportSession session) {
        var o = new JsonObject(); o.addProperty("format_version", 1); o.add("rules", writeSnapshot(session.rules()));
        var settings = new JsonObject(); settings.addProperty("mode", session.settings().mode().name().toLowerCase(Locale.ROOT)); settings.addProperty("target", session.settings().target());
        o.add("settings", settings); o.add("state", writeState(session.state())); o.add("impact_sampler", writeImpactState(session.impactSampler())); return o;
    }
    public static Restore<TransportSession> restoreSession(JsonObject raw, String path) {
        return restore(raw, () -> checked(path, () -> {
            fields(raw, path, "format_version", "rules", "settings", "state", "impact_sampler"); version(raw, path);
            var rules = snapshot(object(raw, "rules", path), path + ".rules");
            var settings = object(raw, "settings", path); fields(settings, path + ".settings", "mode", "target");
            var motion = restoreImpactState(object(raw, "impact_sampler", path), path + ".impact_sampler");
            if (motion.quarantined()) throw error(path, motion.error());
            var savedMode = mode(text(settings, "mode", path), path);
            double savedTarget = number(settings, "target", path);
            return new TransportSession(rules,new Settings(savedMode,savedTarget),state(object(raw,"state",path),rules,path+".state"),motion.value());
        }));
    }
    public static JsonObject writeImpactState(TransportImpactSampler.State state) {
        var o = new JsonObject(); o.addProperty("format_version", 3); o.addProperty("event_sequence", state.eventSequence());
        o.addProperty("peak", state.peak()); o.addProperty("active", state.active()); o.addProperty("armed", state.armed());
        return o;
    }
    public static Restore<TransportImpactSampler.State> restoreImpactState(JsonObject raw, String path) {
        return restore(raw, () -> checked(path, () -> {
            fields(raw, path, "format_version", "event_sequence", "peak", "active", "armed");
            if(integer(raw,"format_version",path)!=3) throw error(path,"Unsupported velocity event save format");
            // Preserve the event sequence/peak, but NEVER restore a continuous velocity baseline or rearm on restart.
            return new TransportImpactSampler.State(integer(raw, "event_sequence", path), number(raw, "peak", path), bool(raw, "active", path),
                bool(raw, "armed", path)).paused();
        }));
    }
    private static <T> Restore<T> restore(JsonObject raw, java.util.function.Supplier<T> reader) {
        try { return new Restore<>(reader.get(), raw, ""); } catch (RuntimeException e) { return new Restore<>(null, raw, e.getMessage()); }
    }
    private static void version(JsonObject o, String path) { if (integer(o, "format_version", path) != 1) throw error(path, "Unsupported transport save format"); }
    static JsonArray list(Collection<? extends Number> values) { var a = new JsonArray(); values.forEach(a::add); return a; }
    private static Mode mode(String value, String path) {
        try { var m = Mode.valueOf(value.toUpperCase(Locale.ROOT)); if (!value.equals(m.name().toLowerCase(Locale.ROOT))) throw error(path, "Non-canonical mode"); return m; }
        catch (IllegalArgumentException e) { throw error(path, "Unknown thermal mode " + value); }
    }
    static void fields(JsonObject o, String path, String... allowed) {
        Set<String> keys = Set.of(allowed); for (String key : o.keySet()) if (!keys.contains(key)) throw error(path + "." + key, "Unknown field");
    }
    private static JsonElement required(JsonObject o, String key, String path) {
        if (!o.has(key) || o.get(key).isJsonNull()) throw error(path + "." + key, "Missing/non-null value required"); return o.get(key);
    }
    static JsonObject requireObject(JsonElement e, String path) { if (e==null || !e.isJsonObject()) throw error(path, "Object required"); return e.getAsJsonObject(); }
    static JsonObject object(JsonObject o, String key, String path) { return requireObject(required(o, key, path), path + "." + key); }
    private static JsonObject optionalObject(JsonObject o, String key, String path) { return o.has(key) ? object(o, key, path) : null; }
    static JsonArray array(JsonObject o, String key, String path) { var e = required(o, key, path); if (!e.isJsonArray()) throw error(path + "." + key, "Array required"); return e.getAsJsonArray(); }
    private static double numeric(JsonElement e, String path) {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw error(path, "Number required");
        double value = e.getAsDouble(); TransportProperties.finite(value); return value;
    }
    static double number(JsonObject o, String key, String path) { return numeric(required(o, key, path), path + "." + key); }
    static Double optionalNumber(JsonObject o, String key, String path) { return o.has(key) ? number(o, key, path) : null; }
    private static long exact(JsonElement e, String path) { numeric(e, path); try { return new BigDecimal(e.getAsString()).longValueExact(); } catch (ArithmeticException ex) { throw error(path, "Exact integer required"); } }
    static long integer(JsonObject o, String key, String path) { return exact(required(o, key, path), path + "." + key); }
    static int intValue(JsonObject o, String key, String path) { return Math.toIntExact(integer(o, key, path)); }
    static List<Double> numbers(JsonObject o, String key, String path) {
        var source = array(o, key, path);
        if (source.size() > 33) throw error(path + "." + key, "Numerical table exceeds bounded model");
        List<Double> values = new ArrayList<>(); for (JsonElement e : source) values.add(numeric(e, path + "." + key)); return values;
    }
    static String string(JsonElement e, String path) { if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw error(path, "String required"); return e.getAsString(); }
    private static String text(JsonObject o, String key, String path) { return string(required(o, key, path), path + "." + key); }
    private static boolean bool(JsonObject o, String key, String path) { var e = required(o, key, path); if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw error(path, "Boolean required"); return e.getAsBoolean(); }
    static IllegalArgumentException error(String path, String message) { return new IllegalArgumentException(path + ": " + message); }
    static <T> T checked(String path, java.util.function.Supplier<T> read) {
        try { return read.get(); } catch (RuntimeException e) { throw error(path, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()); }
    }
}
