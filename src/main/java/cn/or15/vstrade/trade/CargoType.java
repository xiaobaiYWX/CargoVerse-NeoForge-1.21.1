package cn.or15.vstrade.trade;

import java.util.Locale;

public enum CargoType {
    NONE("none"),
    AGRICULTURE("AGRICULTURE"),
    LIVESTOCK("LIVESTOCK"),
    ORE("ORE"),
    WOOD("WOOD"),
    STONE("STONE"),
    FUEL_RESOURCE("FUEL_RESOURCE"),
    TEXTILE("TEXTILE"),
    SECURITY("SECURITY"),
    COMPONENT("COMPONENT"),
    MACHINERY("MACHINERY"),
    ELECTRONICS("ELECTRONICS"),
    CHEMICAL("CHEMICAL"),
    CONSTRUCTION("CONSTRUCTION"),
    STRUCTURAL_MODULE("STRUCTURAL_MODULE"),
    SUPPLIES("SUPPLIES"),
    MEDICAL("MEDICAL"),
    LUXURY("LUXURY"),
    RESEARCH_SAMPLE("RESEARCH_SAMPLE"),
    DATA("DATA"),
    EXPERIMENTAL("EXPERIMENTAL");

    private final String id;

    CargoType(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public String translationKey() {
        return translationKey(this.id);
    }

    public static String translationKey(String raw) {
        return "cargo_type.cargoverse." + normalize(raw);
    }

    public static String normalize(String raw) {
        CargoType type = from(raw);
        return type.id();
    }

    public static CargoType from(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isBlank()) {
            return NONE;
        }
        String normalized = value.toUpperCase(Locale.ROOT);
        for (CargoType type : values()) {
            if (type.name().equals(normalized) || type.id.toUpperCase(Locale.ROOT).equals(normalized)) {
                return type;
            }
        }
        return NONE;
    }
}
