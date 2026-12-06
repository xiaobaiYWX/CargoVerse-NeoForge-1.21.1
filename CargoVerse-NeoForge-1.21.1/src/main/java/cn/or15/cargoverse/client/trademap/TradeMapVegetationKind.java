package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.resources.ResourceLocation;

enum TradeMapVegetationKind {
    ARBOR("arbor_a", "arbor_b", "arbor_c"),
    CONIFER("conifer_t1_d2_d4_a", "conifer_t1_d2_d4_b",
        "conifer_t1_d2_d4_c", "conifer_t1_d2_d4_d"),
    DEAD_WOOD_T0("dead_wood_t0_d0"),
    DEAD_WOOD_T1("dead_wood_t1_d0"),
    DEAD_WOOD_HOT("dead_wood_t3_t4_d0_a", "dead_wood_t3_t4_d0_b",
        "dead_wood_t3_t4_d0_c"),
    DRY_GRASS("dry_grass_a", "dry_grass_b", "dry_grass_c"),
    GRASS("grass_a", "grass_b", "grass_c", "grass_d"),
    GRASSLAND_TREES("grassland_trees_a", "grassland_trees_b", "grassland_trees_c"),
    LICHEN("lichen_a", "lichen_b", "lichen_c", "lichen_d"),
    REED("reed_t1_t2_d4_a", "reed_t1_t2_d4_b", "reed_t1_t2_d4_c",
        "reed_t1_t2_d4_d", "reed_t1_t2_d4_e"),
    SHRUB("shrub_a", "shrub_b", "shrub_c", "shrub_d"),
    SNOW_COVERED_NEEDLES("snow_covered_needles_a", "snow_covered_needles_b",
        "snow_covered_needles_c"),
    TROPICAL_T3("tropical_trees_t3_d4_a", "tropical_trees_t3_d4_b"),
    TROPICAL_SHARED("tropical_trees_t3_t4_d4_a", "tropical_trees_t3_t4_d4_b"),
    TROPICAL_T4("tropical_trees_t4_d4");

    private final ResourceLocation[] textures;

    TradeMapVegetationKind(String... names) {
        this.textures = new ResourceLocation[names.length];
        for (int index = 0; index < names.length; index++) {
            this.textures[index] = ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
                "textures/gui/trade_map/climate/vegetation/" + names[index] + ".png");
        }
    }

    ResourceLocation[] textures() {
        return this.textures.clone();
    }
}
