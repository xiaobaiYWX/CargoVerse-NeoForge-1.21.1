package cn.or15.vstrade.cargo;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CargoAffixHandlers {
    private static final Map<String, CargoAffixHandler> HANDLERS = new LinkedHashMap<>();

    static {
        register("display_only", new NoOpAffixHandler());
        register("time_limit", new TimeLimitAffixHandler());
        register("max_speed", new MaxSpeedAffixHandler());
        register("max_altitude_duration", new MaxAltitudeDurationAffixHandler());
        register("climate_duration", new ClimateDurationAffixHandler());
        register("upright_duration", new UprightDurationAffixHandler());
        register("moisture_proof", new MoistureProofAffixHandler());
        register("cold_proof", new ColdProofAffixHandler());
        register("keep_upright", new KeepUprightAffixHandler());
        register("fragile", new FragileAffixHandler());
    }

    private CargoAffixHandlers() {
    }

    public static void register(String type, CargoAffixHandler handler) {
        if (type == null || type.isBlank() || handler == null) {
            return;
        }
        HANDLERS.put(type.trim(), handler);
    }

    public static CargoAffixHandler get(String type) {
        return type == null ? null : HANDLERS.get(type.trim());
    }
}
