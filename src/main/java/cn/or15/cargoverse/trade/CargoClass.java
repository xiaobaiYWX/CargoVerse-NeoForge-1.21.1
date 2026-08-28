package cn.or15.cargoverse.trade;

/** Fixed first-level classes. Data packs add goods, not classes or icon paths. */
public enum CargoClass {
    NONE("none", 34),
    AGRICULTURE("agriculture", 38),
    AQUATIC("aquatic", 31),
    LIVESTOCK("livestock", 34),
    RAW_RESOURCE("raw_resource", 35),
    PROCESSED_RESOURCE("processed_resource", 37),
    REFINED_RESOURCE("refined_resource", 38),
    ENERGY_FUEL("energy_fuel", 37),
    CHEMICAL_MATERIAL("chemical_material", 38),
    HAZARDOUS_MATERIAL("hazardous_material", 37),
    MACHINERY("machinery", 35),
    VEHICLE("vehicle", 35),
    ELECTRONICS("electronics", 35),
    MECHANICAL_PARTS("mechanical_parts", 34),
    CONSTRUCTION_MATERIAL("construction_material", 37),
    PREFAB_STRUCTURE("prefab_structure", 37),
    GENERAL_SUPPLIES("general_supplies", 34),
    MEDICAL_SUPPLY("medical_supply", 37),
    TOOLS_EQUIPMENT("tools_equipment", 36),
    WEAPON_ARMOR("weapon_armor", 34),
    VALUABLES("valuables", 34),
    RESEARCH_SAMPLE("research_sample", 34),
    ANOMALOUS_CARGO("anomalous_cargo", 34),
    SPECIAL_RESOURCE("special_resource", 34);

    private final String id;
    private final int iconHeight;
    CargoClass(String id, int iconHeight) { this.id = id; this.iconHeight = iconHeight; }
    public String id() { return id; }
    public String translationKey() { return "cargo_class.cargoverse." + id; }

    /** V3 artwork is shared by all goods in this class. */
    public String decalId() { return id; }
    public String iconTexturePath() { return "textures/block/decal/cargo_class/" + id + ".png"; }
    public int iconWidth() { return 32; }
    public int iconHeight() { return iconHeight; }

    public static CargoClass from(String value) {
        for (CargoClass cargoClass : values()) if (cargoClass.id.equals(value)) return cargoClass;
        return NONE;
    }
}
