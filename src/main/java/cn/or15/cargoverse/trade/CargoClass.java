package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

/** Fourteen item transport categories for Minecraft, Create and Aeronautics; NONE is not cargo. */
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
    GENERAL_SUPPLIES("general_supplies", 34);

    private final String id;
    private final int decalHeight;
    CargoClass(String id, int decalHeight) { this.id = id; this.decalHeight = decalHeight; }
    public String id() { return id; }
    public String translationKey() { return "cargo_class.cargoverse." + id; }

    /** V4 artwork is shared only by container decals in this class. */
    public String decalId() { return id; }
    public String decalTexturePath() { return "textures/block/decal/cargo_class/" + id + ".png"; }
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
