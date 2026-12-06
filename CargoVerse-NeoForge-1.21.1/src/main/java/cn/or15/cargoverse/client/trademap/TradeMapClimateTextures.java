package cn.or15.cargoverse.client.trademap;

import java.util.Arrays;

/** Immutable CPU-side climate art snapshot safe for the raster worker. */
final class TradeMapClimateTextures {
    static final int GROUND_COUNT = 5;
    static final int MAX_VEGETATION_SIZE = 128;
    private static volatile Snapshot current = fallback(0L);

    private TradeMapClimateTextures() {
    }

    static Snapshot snapshot() {
        return current;
    }

    static void install(TradeMapClimateTextureSet prepared) {
        TradeMapPatternMaterialPyramid[] grounds = Arrays.copyOf(prepared.grounds(), GROUND_COUNT);
        TradeMapRgbaTexture[][] vegetation = new TradeMapRgbaTexture[
            TradeMapVegetationKind.values().length][];
        for (TradeMapVegetationKind kind : TradeMapVegetationKind.values()) {
            TradeMapRgbaTexture[] source = prepared.vegetation()[kind.ordinal()];
            vegetation[kind.ordinal()] = source == null
                ? new TradeMapRgbaTexture[0] : source.clone();
        }
        current = new Snapshot(grounds, vegetation, current.revision + 1L);
    }

    private static Snapshot fallback(long revision) {
        TradeMapPatternMaterialPyramid[] grounds = new TradeMapPatternMaterialPyramid[GROUND_COUNT];
        for (int index = 0; index < grounds.length; index++) {
            grounds[index] = TradeMapPatternMaterialPyramid.generate(
                TradeMapPatternMaterial.transparent(),
                TradeMapFillMaterials.MAX_MATERIAL_LOD);
        }
        TradeMapRgbaTexture[][] vegetation = new TradeMapRgbaTexture[
            TradeMapVegetationKind.values().length][0];
        return new Snapshot(grounds, vegetation, revision);
    }

    static final class Snapshot {
        private final TradeMapPatternMaterialPyramid[] grounds;
        private final TradeMapRgbaTexture[][] vegetation;
        private final long revision;

        private Snapshot(TradeMapPatternMaterialPyramid[] grounds,
                         TradeMapRgbaTexture[][] vegetation, long revision) {
            this.grounds = grounds;
            this.vegetation = vegetation;
            this.revision = revision;
        }

        int sampleGround(int band, long globalPixelX, long globalPixelZ, int lod) {
            int safeBand = Math.max(0, Math.min(GROUND_COUNT - 1, band));
            return this.grounds[safeBand].sampleArgb(globalPixelX, globalPixelZ, lod);
        }

        TradeMapRgbaTexture vegetation(TradeMapVegetationKind kind, int variant) {
            TradeMapRgbaTexture[] variants = this.vegetation[kind.ordinal()];
            if (variants.length == 0) return TradeMapRgbaTexture.missing();
            return variants[Math.floorMod(variant, variants.length)];
        }

        int variantCount(TradeMapVegetationKind kind) {
            return this.vegetation[kind.ordinal()].length;
        }

        long revision() {
            return this.revision;
        }
    }
}
