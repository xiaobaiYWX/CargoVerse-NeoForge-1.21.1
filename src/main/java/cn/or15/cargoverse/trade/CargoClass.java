package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

/** Four physical forms. Removed categories remain exclusively for frozen asset/statistic decoding. */
public enum CargoClass {
    NONE("none", 34),
    AGRICULTURE("agriculture", 38),
    RAW_RESOURCE("raw_resource", 35),
    PROCESSED_RESOURCE("processed_resource", 37),
    CONSTRUCTION_MATERIAL("construction_material", 37),
    FOOD("food", 31),
    ENERGY_FUEL("energy_fuel", 37),
    CHEMICAL_MATERIAL("chemical_material", 38),
    MECHANICAL_PARTS("mechanical_parts", 34),
    MACHINERY("machinery", 35),
    ELECTRONICS("electronics", 35),
    VEHICLE("vehicle", 35),
    LOGISTICS_EQUIPMENT("logistics_equipment", 37),
    TOOLS_EQUIPMENT("tools_equipment", 36),
    GENERAL_SUPPLIES("general_supplies", 34),
    SOLID("solid", 37), BULK("bulk", 35), POWDER("powder", 38),
    LIQUID("liquid",38), GAS("gas",37), LIVING("living",38);

    private final String id;
    private final int decalHeight;
    CargoClass(String id, int decalHeight) { this.id = id; this.decalHeight = decalHeight; }
    public String id() { return id; }
    public String translationKey() { return "cargo_class.cargoverse." + id; }

    /** Existing artwork for form icons and legacy snapshot decoding, not live cargo decal selection. */
    public String decalId() { return switch(this) { case SOLID -> "construction_material"; case BULK -> "raw_resource"; case POWDER, LIQUID -> "chemical_material"; case GAS -> "energy_fuel"; case LIVING -> "agriculture"; default -> id; }; }
    public String decalTexturePath() { return "textures/block/decal/cargo_class/" + decalId() + ".png"; }
    public boolean current() { return this == SOLID || this == LIQUID || this == GAS || this == LIVING; }
    public int decalWidth() { return 32; }
    public int decalHeight() { return decalHeight; }
    public ResourceLocation iconTexture() {
        return ResourceLocation.fromNamespaceAndPath("cargoverse",
            decalTexturePath());
    }

    /** Strict configuration lookup. Removed names are not aliases and NONE is only an empty-state marker. */
    public static CargoClass require(String value) {
        CargoClass type = from(value);
        if (type == NONE) throw new IllegalArgumentException("Unknown or non-business cargo class " + value);
        return type;
    }

    public static CargoClass from(String value) {
        for (CargoClass cargoClass : values()) if (cargoClass.id.equals(value)) return cargoClass;
        return NONE;
    }
}
