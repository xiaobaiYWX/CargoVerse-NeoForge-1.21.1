package cn.or15.cargoverse.client.trademap;

/**
 * Immutable mip chain for a world-aligned fill image. Each level covers the same
 * world-space period with half the preceding level's pixel density.
 */
final class TradeMapFillMaterialPyramid {
    private final TradeMapFillMaterial[] levels;

    private TradeMapFillMaterialPyramid(TradeMapFillMaterial[] levels) {
        this.levels = levels;
    }

    static TradeMapFillMaterialPyramid generate(TradeMapFillMaterial base, int maxLod) {
        TradeMapFillMaterial[] levels = new TradeMapFillMaterial[maxLod + 1];
        levels[0] = base;
        for (int lod = 1; lod < levels.length; lod++) {
            levels[lod] = levels[lod - 1].downsample2x();
        }
        return new TradeMapFillMaterialPyramid(levels);
    }

    static TradeMapFillMaterialPyramid withOverrides(TradeMapFillMaterial base,
                                                      TradeMapFillMaterial[] overrides,
                                                      int maxLod) {
        TradeMapFillMaterial[] levels = new TradeMapFillMaterial[maxLod + 1];
        levels[0] = base;
        for (int lod = 1; lod < levels.length; lod++) {
            TradeMapFillMaterial generated = levels[lod - 1].downsample2x();
            TradeMapFillMaterial override = lod < overrides.length ? overrides[lod] : null;
            if (override != null
                && override.width() == generated.width()
                && override.height() == generated.height()) {
                levels[lod] = override;
            } else {
                levels[lod] = generated;
            }
        }
        return new TradeMapFillMaterialPyramid(levels);
    }

    int sampleArgb(long globalPixelX, long globalPixelZ, int lod) {
        int safeLod = Math.max(0, Math.min(this.levels.length - 1, lod));
        long factor = 1L << safeLod;
        return this.levels[safeLod].sampleArgb(
            Math.floorDiv(globalPixelX, factor), Math.floorDiv(globalPixelZ, factor));
    }

    int representativeArgb() {
        return this.levels[0].representativeArgb();
    }

    TradeMapFillMaterial level(int lod) {
        return this.levels[Math.max(0, Math.min(this.levels.length - 1, lod))];
    }
}
