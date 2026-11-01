package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.FastColor;

/** CPU-only raster stage. Instances are never given access to the live map store. */
final class TradeMapTileRasterizer {
    private TradeMapTileRasterizer() {
    }

    static NativeImage rasterize(TradeMapRasterSnapshot snapshot) {
        int factor = 1 << snapshot.lod();
        int cellCount = TradeMapTile.SIZE / factor;
        int size = cellCount * TradeMapTileTextureCache.RASTER_PIXELS_PER_CELL;
        int globalBaseX = snapshot.globalBaseX();
        int globalBaseZ = snapshot.globalBaseZ();
        int halo = TradeMapTileTextureCache.REGION_HALO_CELLS;
        int paddedCellCount = cellCount + halo * 2;
        TradeMapRenderCell[][] cells = new TradeMapRenderCell[paddedCellCount][paddedCellCount];
        for (int z = -halo; z < cellCount + halo; z++) {
            for (int x = -halo; x < cellCount + halo; x++) {
                cells[z + halo][x + halo] = snapshot.aggregate(
                    globalBaseX + x * factor, globalBaseZ + z * factor, factor);
            }
        }
        TradeMapSmallLandFilter.apply(cells);

        TradeMapRasterMasks masks = TradeMapRasterMasks.build(cells,
            TradeMapTileTextureCache.RASTER_PIXELS_PER_CELL, factor);
        TradeMapFillMaterials.Snapshot fillMaterials = snapshot.fillMaterials();
        NativeImage image = new NativeImage(size, size, false);
        int rasterOrigin = halo * TradeMapTileTextureCache.RASTER_PIXELS_PER_CELL;
        int globalBasePixelX = globalBaseX * TradeMapTile.SAMPLE_BLOCKS;
        int globalBasePixelZ = globalBaseZ * TradeMapTile.SAMPLE_BLOCKS;
        try {
            for (int pixelZ = 0; pixelZ < size; pixelZ++) {
                for (int pixelX = 0; pixelX < size; pixelX++) {
                    int paddedIndex = masks.rasterIndex(
                        rasterOrigin + pixelX, rasterOrigin + pixelZ);
                    int globalPixelX = globalBasePixelX + pixelX * factor;
                    int globalPixelZ = globalBasePixelZ + pixelZ * factor;
                    image.setPixelRGBA(pixelX, pixelZ, FastColor.ABGR32.fromArgb32(
                        renderPixel(masks, fillMaterials, snapshot.climateTextures(), paddedIndex,
                            globalPixelX, globalPixelZ, snapshot.lod(), factor)));
                }
            }
            TradeMapVegetationRenderer.render(image, snapshot, globalBaseX, globalBaseZ,
                factor, masks, halo);
            return image;
        } catch (RuntimeException | Error failure) {
            image.close();
            throw failure;
        }
    }

    private static int renderPixel(TradeMapRasterMasks masks,
                                   TradeMapFillMaterials.Snapshot fillMaterials,
                                   TradeMapClimateTextures.Snapshot climateTextures,
                                   int paddedRasterIndex, int globalPixelX,
                                   int globalPixelZ, int lod, int lodFactor) {
        int reliefDepth = masks.reliefDepth(paddedRasterIndex);
        int rendered;
        if (reliefDepth > 0) {
            int sourceCell = masks.reliefSourceCell(paddedRasterIndex);
            int sourceArgb = baseArgb(fillMaterials, climateTextures,
                masks.cell(sourceCell), globalPixelX,
                globalPixelZ - reliefDepth * lodFactor, lod);
            rendered = TradeMapIslandRelief.apply(sourceArgb, reliefDepth,
                masks.reliefOutline(paddedRasterIndex));
        } else {
            int ownerCell = masks.ownerCell(paddedRasterIndex);
            TradeMapRenderCell cell = masks.cell(ownerCell);
            rendered = baseArgb(fillMaterials, climateTextures, cell,
                globalPixelX, globalPixelZ, lod);
            if (cell.region() == TradeMapFillRegion.LAND) {
                rendered = TradeMapLandBoundaryShading.apply(cell.region(), rendered,
                    masks.boundaryDistance(paddedRasterIndex));
            }
        }
        return masks.heightShadowSourceCell(paddedRasterIndex) >= 0
            ? TradeMapHeightShadow.apply(rendered) : rendered;
    }

    private static int baseArgb(TradeMapFillMaterials.Snapshot fillMaterials,
                                TradeMapClimateTextures.Snapshot climateTextures,
                                TradeMapRenderCell cell, int globalPixelX,
                                int globalPixelZ, int lod) {
        int argb;
        if (cell.isLand()) {
            int parchment = fillMaterials.sampleArgb(TradeMapFillRegion.WATER,
                globalPixelX, globalPixelZ, lod);
            int pattern = climateTextures.sampleGround(cell.precipitation().groundBand(),
                globalPixelX, globalPixelZ, lod);
            argb = TradeMapColorComposite.over(pattern, parchment);
        } else {
            argb = fillMaterials.sampleArgb(cell.region(), globalPixelX, globalPixelZ, lod);
        }
        return cell.isLand()
            ? TradeMapHeightShading.apply(argb, cell.displayHeight()) : argb;
    }
}
