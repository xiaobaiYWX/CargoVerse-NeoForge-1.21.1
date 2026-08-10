package cn.or15.cargoverse.trade;

public enum CargoType {
    NONE("none"),
    AGRICULTURE("agriculture"),
    LIVESTOCK("livestock"),
    ORE("ore"),
    WOOD("wood"),
    STONE("stone"),
    FUEL_RESOURCE("fuel_resource"),
    TEXTILE("textile"),
    SECURITY("security"),
    COMPONENT("component"),
    MACHINERY("machinery"),
    ELECTRONICS("electronics"),
    CHEMICAL("chemical"),
    CONSTRUCTION("construction"),
    STRUCTURAL_MODULE("structural_module"),
    SUPPLIES("supplies"),
    MEDICAL("medical"),
    LUXURY("luxury"),
    RESEARCH_SAMPLE("research_sample"),
    DATA("data"),
    EXPERIMENTAL("experimental");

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
        for (CargoType type : values()) {
            if (type.id.equals(value)) {
                return type;
            }
        }
        return NONE;
    }
}
