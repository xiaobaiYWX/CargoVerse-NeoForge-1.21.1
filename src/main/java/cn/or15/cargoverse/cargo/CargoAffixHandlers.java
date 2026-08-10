package cn.or15.cargoverse.cargo;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CargoAffixHandlers {
    private static final Map<String, CargoAffixHandler> HANDLERS = new LinkedHashMap<>();

    static {
        register("time_limit", new TimeLimitAffixHandler());
        register("moisture_proof", new MoistureProofAffixHandler());
        register("cold_proof", new ColdProofAffixHandler());
        register("keep_upright", new KeepUprightAffixHandler());
        register("fragile", new FragileAffixHandler());
        register("cold_chain", new ColdChainAffixHandler());
        register("height_limit", new HeightLimitAffixHandler());
        register("light_sensitive", new LightSensitiveAffixHandler());
        register("radioactive", new RadioactiveAffixHandler());
        register("flammable", new FlammableAffixHandler());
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
