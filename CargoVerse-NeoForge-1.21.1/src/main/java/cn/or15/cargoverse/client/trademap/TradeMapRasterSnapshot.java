package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import java.util.Arrays;

/** Immutable semantic input copied on the client thread for one background raster task. */
final class TradeMapRasterSnapshot {
    private static final int VEGETATION_MARGIN =
        TradeMapVegetationRenderer.ENUMERATION_MARGIN_SAMPLES
            + TradeMapVegetationRenderer.MIN_SPACING_SAMPLES;

    private final int tileX;
    private final int tileZ;
    private final int lod;
    private final long revisionStamp;
    private final TradeMapFillMaterials.Snapshot fillMaterials;
    private final TradeMapClimateTextures.Snapshot climateTextures;
    private final long placementSeed;
    private final int minSampleX;
    private final int minSampleZ;
    private final int width;
    private final int height;
    private final byte[] regions;
    private final int[] surfaceHeights;
    private final int[] climates;
    private final byte[] precipitations;

    private TradeMapRasterSnapshot(int tileX, int tileZ, int lod, long revisionStamp,
                                   TradeMapFillMaterials.Snapshot fillMaterials,
                                   TradeMapClimateTextures.Snapshot climateTextures,
                                   long placementSeed, int minSampleX, int minSampleZ,
                                   int width, int height, byte[] regions,
                                   int[] surfaceHeights,
                                   int[] climates, byte[] precipitations) {
        this.tileX = tileX;
        this.tileZ = tileZ;
        this.lod = lod;
        this.revisionStamp = revisionStamp;
        this.fillMaterials = fillMaterials;
        this.climateTextures = climateTextures;
        this.placementSeed = placementSeed;
        this.minSampleX = minSampleX;
        this.minSampleZ = minSampleZ;
        this.width = width;
        this.height = height;
        this.regions = regions;
        this.surfaceHeights = surfaceHeights;
        this.climates = climates;
        this.precipitations = precipitations;
    }

    static TradeMapRasterSnapshot capture(TradeMapStore store, int tileX, int tileZ,
                                          int lod, long revisionStamp) {
        return capture(store, tileX, tileZ, lod, revisionStamp,
            TradeMapFillMaterials.snapshot(), TradeMapClimateTextures.snapshot());
    }

    static TradeMapRasterSnapshot capture(TradeMapStore store, int tileX, int tileZ,
                                          int lod, long revisionStamp,
                                          TradeMapFillMaterials.Snapshot fillMaterials,
                                          TradeMapClimateTextures.Snapshot climateTextures) {
        int factor = 1 << lod;
        int margin = Math.max(TradeMapTileTextureCache.REGION_HALO_CELLS * factor,
            VEGETATION_MARGIN);
        int width = TradeMapTile.SIZE + margin * 2;
        int height = width;
        int baseX = tileX * TradeMapTile.SIZE;
        int baseZ = tileZ * TradeMapTile.SIZE;
        byte[] regions = new byte[width * height];
        int[] heights = new int[width * height];
        int[] climates = new int[width * height];
        byte[] precipitations = new byte[width * height];
        store.copyRenderSamples(baseX - margin, baseZ - margin, width, height,
            regions, heights, climates, precipitations);
        return new TradeMapRasterSnapshot(tileX, tileZ, lod, revisionStamp, fillMaterials,
            climateTextures, store.placementSeed(), baseX - margin, baseZ - margin,
            width, height, regions, heights, climates, precipitations);
    }

    int tileX() {
        return this.tileX;
    }

    int tileZ() {
        return this.tileZ;
    }

    int lod() {
        return this.lod;
    }

    long revisionStamp() {
        return this.revisionStamp;
    }

    long placementSeed() {
        return this.placementSeed;
    }

    TradeMapFillMaterials.Snapshot fillMaterials() {
        return this.fillMaterials;
    }

    TradeMapClimateTextures.Snapshot climateTextures() {
        return this.climateTextures;
    }

    int globalBaseX() {
        return this.tileX * TradeMapTile.SIZE;
    }

    int globalBaseZ() {
        return this.tileZ * TradeMapTile.SIZE;
    }

    TradeMapFillRegion regionAt(int sampleX, int sampleZ) {
        int index = index(sampleX, sampleZ);
        return index < 0 ? TradeMapFillRegion.UNEXPLORED
            : TradeMapFillRegion.fromPersistentId(Byte.toUnsignedInt(this.regions[index]));
    }

    int heightAt(int sampleX, int sampleZ) {
        int index = index(sampleX, sampleZ);
        return index < 0 ? TradeMapSample.NO_SURFACE : this.surfaceHeights[index];
    }

    int temperatureAt(int sampleX, int sampleZ) {
        int index = index(sampleX, sampleZ);
        return index < 0 ? 0 : TradeMapClimate.temperature(this.climates[index]);
    }

    int downfallAt(int sampleX, int sampleZ) {
        int index = index(sampleX, sampleZ);
        return index < 0 ? 0 : TradeMapClimate.downfall(this.climates[index]);
    }

    TradeMapPrecipitation precipitationAt(int sampleX, int sampleZ) {
        int index = index(sampleX, sampleZ);
        return index < 0 ? TradeMapPrecipitation.NONE
            : TradeMapPrecipitation.fromPersistentId(
                Byte.toUnsignedInt(this.precipitations[index]));
    }

    TradeMapRenderCell aggregate(int startSampleX, int startSampleZ, int factor) {
        if (factor == 1) {
            TradeMapFillRegion region = regionAt(startSampleX, startSampleZ);
            int height = heightAt(startSampleX, startSampleZ);
            if (region != TradeMapFillRegion.LAND || height == TradeMapSample.NO_SURFACE) {
                return TradeMapRenderCell.withoutSurface(region);
            }
            return new TradeMapRenderCell(region, height, height, height,
                TradeMapClimate.band(temperatureAt(startSampleX, startSampleZ)),
                TradeMapClimate.band(downfallAt(startSampleX, startSampleZ)),
                precipitationAt(startSampleX, startSampleZ));
        }

        int[] counts = new int[TradeMapFillRegion.values().length];
        int[] landHeights = new int[factor * factor];
        int[] temperatureCounts = new int[5];
        int[] downfallCounts = new int[5];
        int[] precipitationCounts = new int[TradeMapPrecipitation.values().length];
        int landHeightCount = 0;
        for (int z = 0; z < factor; z++) {
            for (int x = 0; x < factor; x++) {
                int sampleX = startSampleX + x;
                int sampleZ = startSampleZ + z;
                TradeMapFillRegion region = regionAt(sampleX, sampleZ);
                counts[region.ordinal()]++;
                int height = heightAt(sampleX, sampleZ);
                if (region == TradeMapFillRegion.LAND && height != TradeMapSample.NO_SURFACE) {
                    landHeights[landHeightCount++] = height;
                    temperatureCounts[TradeMapClimate.band(
                        temperatureAt(sampleX, sampleZ))]++;
                    downfallCounts[TradeMapClimate.band(
                        downfallAt(sampleX, sampleZ))]++;
                    precipitationCounts[precipitationAt(sampleX, sampleZ).ordinal()]++;
                }
            }
        }
        TradeMapFillRegion region = TradeMapRegionAggregator.aggregateCounts(counts);
        if (region != TradeMapFillRegion.LAND || landHeightCount == 0) {
            return TradeMapRenderCell.withoutSurface(region);
        }
        Arrays.sort(landHeights, 0, landHeightCount);
        return new TradeMapRenderCell(region, landHeights[(landHeightCount - 1) / 2],
            landHeights[0], landHeights[landHeightCount - 1],
            TradeMapRegionAggregator.dominantBand(temperatureCounts),
            TradeMapRegionAggregator.dominantBand(downfallCounts),
            TradeMapRegionAggregator.dominantPrecipitation(precipitationCounts));
    }

    private int index(int sampleX, int sampleZ) {
        int localX = sampleX - this.minSampleX;
        int localZ = sampleZ - this.minSampleZ;
        if (localX < 0 || localX >= this.width || localZ < 0 || localZ >= this.height) {
            return -1;
        }
        return localZ * this.width + localX;
    }
}
