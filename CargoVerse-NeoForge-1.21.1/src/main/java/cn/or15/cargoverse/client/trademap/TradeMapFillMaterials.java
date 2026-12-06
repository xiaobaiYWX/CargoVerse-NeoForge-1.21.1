package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import net.minecraft.resources.ResourceLocation;

/** Shared parchment texture plus one uniform color adjustment per fill region. */
final class TradeMapFillMaterials {
    static final int FALLBACK_PARCHMENT = 0xFFDDAC5C;
    static final int FALLBACK_UNEXPLORED_PARCHMENT = 0xFFD3A459;
    static final int MAX_TEXTURE_SIZE = TradeMapTile.WORLD_BLOCKS;
    static final int MAX_MATERIAL_LOD = 3;

    private static volatile Snapshot current = new Snapshot(
        TradeMapFillMaterial.solid(FALLBACK_PARCHMENT),
        TradeMapFillMaterialPyramid.generate(
            TradeMapFillMaterial.solid(FALLBACK_UNEXPLORED_PARCHMENT), MAX_MATERIAL_LOD), 0L);

    private TradeMapFillMaterials() {
    }

    static Snapshot snapshot() {
        return current;
    }

    static void install(TradeMapFillMaterialSet materials) {
        current = new Snapshot(materials.explored(), materials.unexplored(),
            current.revision + 1L);
    }

    static ResourceLocation exploredTextureLocation() {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/trade_map/base_map.png");
    }

    static ResourceLocation unexploredTextureLocation() {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/trade_map/unknown_base_map.png");
    }

    static ResourceLocation unexploredTextureLocation(int lod) {
        if (lod <= 0) return unexploredTextureLocation();
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/trade_map/unknown_base_map_lod" + lod + ".png");
    }

    static boolean supportedDimension(int value) {
        return value > 0 && value <= MAX_TEXTURE_SIZE && (value & (value - 1)) == 0;
    }

    static final class Snapshot {
        private final TradeMapFillMaterial parchment;
        private final TradeMapFillMaterialPyramid unexploredParchment;
        private final long revision;

        Snapshot(TradeMapFillMaterial parchment,
                 TradeMapFillMaterialPyramid unexploredParchment, long revision) {
            this.parchment = parchment;
            this.unexploredParchment = unexploredParchment;
            this.revision = revision;
        }

        Snapshot(TradeMapFillMaterial parchment,
                 TradeMapFillMaterial unexploredParchment, long revision) {
            this(parchment, TradeMapFillMaterialPyramid.generate(unexploredParchment,
                MAX_MATERIAL_LOD), revision);
        }

        int sampleArgb(TradeMapFillRegion region, long globalPixelX, long globalPixelZ) {
            return sampleArgb(region, globalPixelX, globalPixelZ, 0);
        }

        int sampleArgb(TradeMapFillRegion region, long globalPixelX, long globalPixelZ,
                       int lod) {
            int base = region == TradeMapFillRegion.UNEXPLORED
                ? this.unexploredParchment.sampleArgb(globalPixelX, globalPixelZ, lod)
                : this.parchment.sampleArgb(globalPixelX, globalPixelZ);
            return TradeMapFillAdjustment.forRegion(region).apply(base);
        }

        int representativeArgb(TradeMapFillRegion region) {
            int representative = region == TradeMapFillRegion.UNEXPLORED
                ? this.unexploredParchment.representativeArgb()
                : this.parchment.representativeArgb();
            return TradeMapFillAdjustment.forRegion(region)
                .apply(representative);
        }

        long revision() {
            return this.revision;
        }
    }
}
