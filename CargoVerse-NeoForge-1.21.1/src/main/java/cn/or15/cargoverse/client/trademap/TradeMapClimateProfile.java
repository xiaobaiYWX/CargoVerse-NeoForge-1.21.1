package cn.or15.cargoverse.client.trademap;

/** One explicit cell in the five-by-five temperature/downfall visual matrix. */
record TradeMapClimateProfile(TradeMapVegetationKind[] vegetation) {
    private static final TradeMapClimateProfile[][] MATRIX = {
        {
            profile(TradeMapVegetationKind.DEAD_WOOD_T0, TradeMapVegetationKind.LICHEN),
            profile(TradeMapVegetationKind.LICHEN),
            profile(TradeMapVegetationKind.LICHEN),
            profile(TradeMapVegetationKind.LICHEN,
                TradeMapVegetationKind.SNOW_COVERED_NEEDLES),
            profile(TradeMapVegetationKind.SNOW_COVERED_NEEDLES,
                TradeMapVegetationKind.LICHEN)
        },
        {
            profile(TradeMapVegetationKind.DEAD_WOOD_T1,
                TradeMapVegetationKind.DRY_GRASS),
            profile(TradeMapVegetationKind.DRY_GRASS, TradeMapVegetationKind.LICHEN),
            profile(TradeMapVegetationKind.CONIFER, TradeMapVegetationKind.GRASS),
            profile(TradeMapVegetationKind.CONIFER, TradeMapVegetationKind.SHRUB),
            profile(TradeMapVegetationKind.CONIFER, TradeMapVegetationKind.REED)
        },
        {
            profile(TradeMapVegetationKind.DRY_GRASS),
            profile(TradeMapVegetationKind.DRY_GRASS, TradeMapVegetationKind.SHRUB),
            profile(TradeMapVegetationKind.GRASS, TradeMapVegetationKind.SHRUB),
            profile(TradeMapVegetationKind.ARBOR, TradeMapVegetationKind.GRASS),
            profile(TradeMapVegetationKind.ARBOR, TradeMapVegetationKind.REED)
        },
        {
            profile(TradeMapVegetationKind.DEAD_WOOD_HOT,
                TradeMapVegetationKind.DRY_GRASS),
            profile(TradeMapVegetationKind.DRY_GRASS,
                TradeMapVegetationKind.GRASSLAND_TREES),
            profile(TradeMapVegetationKind.GRASS,
                TradeMapVegetationKind.GRASSLAND_TREES),
            profile(TradeMapVegetationKind.ARBOR,
                TradeMapVegetationKind.GRASSLAND_TREES, TradeMapVegetationKind.SHRUB),
            profile(TradeMapVegetationKind.TROPICAL_T3,
                TradeMapVegetationKind.TROPICAL_SHARED, TradeMapVegetationKind.SHRUB)
        },
        {
            profile(TradeMapVegetationKind.DEAD_WOOD_HOT,
                TradeMapVegetationKind.DRY_GRASS),
            profile(TradeMapVegetationKind.DRY_GRASS,
                TradeMapVegetationKind.GRASSLAND_TREES),
            profile(TradeMapVegetationKind.GRASS,
                TradeMapVegetationKind.GRASSLAND_TREES),
            profile(TradeMapVegetationKind.GRASSLAND_TREES,
                TradeMapVegetationKind.SHRUB),
            profile(TradeMapVegetationKind.TROPICAL_SHARED,
                TradeMapVegetationKind.TROPICAL_T4, TradeMapVegetationKind.SHRUB)
        }
    };

    TradeMapClimateProfile {
        vegetation = vegetation == null ? new TradeMapVegetationKind[0] : vegetation.clone();
    }

    static TradeMapClimateProfile forBands(int temperatureBand, int downfallBand) {
        return MATRIX[Math.max(0, Math.min(4, temperatureBand))]
            [Math.max(0, Math.min(4, downfallBand))];
    }

    @Override
    public TradeMapVegetationKind[] vegetation() {
        return this.vegetation.clone();
    }

    boolean allows(TradeMapVegetationKind kind) {
        for (TradeMapVegetationKind allowed : this.vegetation) {
            if (allowed == kind) return true;
        }
        return false;
    }

    private static TradeMapClimateProfile profile(TradeMapVegetationKind... vegetation) {
        return new TradeMapClimateProfile(vegetation);
    }
}
