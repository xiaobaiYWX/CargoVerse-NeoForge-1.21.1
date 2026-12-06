package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

import java.util.Arrays;

/** Fixed-world-grid LOD aggregation. It is never used for gameplay queries. */
final class TradeMapRegionAggregator {
    private TradeMapRegionAggregator() {
    }

    static TradeMapFillRegion aggregate(TradeMapTile tile, int startX, int startZ, int factor) {
        int[] counts = new int[TradeMapFillRegion.values().length];
        for (int z = startZ; z < startZ + factor; z++) {
            for (int x = startX; x < startX + factor; x++) {
                counts[tile.get(x, z).region().ordinal()]++;
            }
        }
        return aggregateCounts(counts);
    }

    static TradeMapFillRegion aggregate(TradeMapStore store, int startSampleX,
                                        int startSampleZ, int factor) {
        return aggregateForRender(store, startSampleX, startSampleZ, factor).region();
    }

    static TradeMapRenderCell aggregateForRender(TradeMapStore store, int startSampleX,
                                                  int startSampleZ, int factor) {
        if (factor == 1) return TradeMapRenderCell.fromSample(store.sample(startSampleX, startSampleZ));
        return aggregateForRender((x, z) -> store.sample(startSampleX + x, startSampleZ + z), factor);
    }

    static TradeMapRenderCell aggregateForRender(TradeMapTile tile, int startX,
                                                  int startZ, int factor) {
        if (factor == 1) return TradeMapRenderCell.fromSample(tile.get(startX, startZ));
        return aggregateForRender((x, z) -> tile.get(startX + x, startZ + z), factor);
    }

    private static TradeMapRenderCell aggregateForRender(SampleSource samples, int factor) {
        int[] counts = new int[TradeMapFillRegion.values().length];
        int[] landHeights = new int[factor * factor];
        int[] temperatureCounts = new int[5];
        int[] downfallCounts = new int[5];
        int[] precipitationCounts = new int[TradeMapPrecipitation.values().length];
        int landHeightCount = 0;
        for (int z = 0; z < factor; z++) {
            for (int x = 0; x < factor; x++) {
                TradeMapSample sample = samples.sample(x, z);
                counts[sample.region().ordinal()]++;
                if (sample.region() == TradeMapFillRegion.LAND
                    && sample.surfaceY() != TradeMapSample.NO_SURFACE) {
                    landHeights[landHeightCount++] = sample.surfaceY();
                    temperatureCounts[TradeMapClimate.band(sample.temperature())]++;
                    downfallCounts[TradeMapClimate.band(sample.downfall())]++;
                    precipitationCounts[sample.precipitation().ordinal()]++;
                }
            }
        }
        TradeMapFillRegion region = aggregateCounts(counts);
        if (region != TradeMapFillRegion.LAND || landHeightCount == 0) {
            return TradeMapRenderCell.withoutSurface(region);
        }

        Arrays.sort(landHeights, 0, landHeightCount);
        int medianHeight = landHeights[(landHeightCount - 1) / 2];
        return new TradeMapRenderCell(region, medianHeight,
            landHeights[0], landHeights[landHeightCount - 1],
            dominantBand(temperatureCounts), dominantBand(downfallCounts),
            dominantPrecipitation(precipitationCounts));
    }

    @FunctionalInterface
    private interface SampleSource {
        TradeMapSample sample(int x, int z);
    }

    static TradeMapFillRegion aggregateCounts(int[] counts) {
        int total = 0;
        for (int count : counts) total += Math.max(0, count);
        if (total == 0) return TradeMapFillRegion.UNEXPLORED;
        int unexplored = count(counts, TradeMapFillRegion.UNEXPLORED);
        if (unexplored * 2 >= total) return TradeMapFillRegion.UNEXPLORED;

        int explored = total - unexplored;
        int land = count(counts, TradeMapFillRegion.LAND);
        int lava = count(counts, TradeMapFillRegion.LAVA);
        if (land * 4 >= explored) return TradeMapFillRegion.LAND;
        if (lava * 8 >= explored) return TradeMapFillRegion.LAVA;

        TradeMapFillRegion selected = TradeMapFillRegion.VOID;
        int selectedCount = -1;
        for (TradeMapFillRegion region : new TradeMapFillRegion[]{
            TradeMapFillRegion.LAND, TradeMapFillRegion.LAVA,
            TradeMapFillRegion.WATER, TradeMapFillRegion.VOID
        }) {
            int value = count(counts, region);
            if (value > selectedCount) {
                selected = region;
                selectedCount = value;
            }
        }
        return selected;
    }

    private static int count(int[] counts, TradeMapFillRegion region) {
        return region.ordinal() < counts.length ? Math.max(0, counts[region.ordinal()]) : 0;
    }

    static int dominantBand(int[] counts) {
        int selected = TradeMapClimate.DEFAULT_BAND;
        int selectedCount = -1;
        for (int band = 0; band < Math.min(5, counts.length); band++) {
            if (counts[band] > selectedCount) {
                selected = band;
                selectedCount = counts[band];
            }
        }
        return selected;
    }

    static TradeMapPrecipitation dominantPrecipitation(int[] counts) {
        TradeMapPrecipitation selected = TradeMapPrecipitation.RAIN;
        int selectedCount = -1;
        for (TradeMapPrecipitation precipitation : TradeMapPrecipitation.values()) {
            int count = precipitation.ordinal() < counts.length
                ? counts[precipitation.ordinal()] : 0;
            if (count > selectedCount) {
                selected = precipitation;
                selectedCount = count;
            }
        }
        return selected;
    }
}
