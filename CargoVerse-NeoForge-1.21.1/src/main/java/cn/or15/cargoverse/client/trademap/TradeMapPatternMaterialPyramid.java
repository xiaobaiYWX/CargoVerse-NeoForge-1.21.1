package cn.or15.cargoverse.client.trademap;

/** World-aligned mip chain for a seamless RGBA ground overlay. */
final class TradeMapPatternMaterialPyramid {
    private final TradeMapPatternMaterial[] levels;

    private TradeMapPatternMaterialPyramid(TradeMapPatternMaterial[] levels) {
        this.levels = levels;
    }

    static TradeMapPatternMaterialPyramid generate(TradeMapPatternMaterial base, int maxLod) {
        TradeMapPatternMaterial[] levels = new TradeMapPatternMaterial[maxLod + 1];
        levels[0] = base;
        for (int lod = 1; lod < levels.length; lod++) {
            levels[lod] = levels[lod - 1].downsample2x();
        }
        return new TradeMapPatternMaterialPyramid(levels);
    }

    int sampleArgb(long globalPixelX, long globalPixelZ, int lod) {
        int safeLod = Math.max(0, Math.min(this.levels.length - 1, lod));
        long factor = 1L << safeLod;
        return this.levels[safeLod].sampleArgb(
            Math.floorDiv(globalPixelX, factor), Math.floorDiv(globalPixelZ, factor));
    }
}
