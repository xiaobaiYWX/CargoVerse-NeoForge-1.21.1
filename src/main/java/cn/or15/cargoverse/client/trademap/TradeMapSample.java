package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

/** Persistent semantic data for one client-observed map area. */
public record TradeMapSample(TradeMapFillRegion region, int surfaceY,
                             int temperature, int downfall,
                             TradeMapPrecipitation precipitation) {
    public static final int NO_SURFACE = Integer.MIN_VALUE;
    public static final TradeMapSample UNEXPLORED = new TradeMapSample(
        TradeMapFillRegion.UNEXPLORED, NO_SURFACE, 0, 0, TradeMapPrecipitation.NONE);

    public TradeMapSample(TradeMapFillRegion region, int surfaceY) {
        this(region, surfaceY, 0, 0, TradeMapPrecipitation.RAIN);
    }

    public TradeMapSample(TradeMapFillRegion region, int surfaceY,
                          int temperature, int downfall) {
        this(region, surfaceY, temperature, downfall, TradeMapPrecipitation.RAIN);
    }

    public TradeMapSample {
        region = region == null ? TradeMapFillRegion.UNEXPLORED : region;
        if (region == TradeMapFillRegion.UNEXPLORED || region == TradeMapFillRegion.VOID) {
            surfaceY = NO_SURFACE;
        }
        if (region == TradeMapFillRegion.UNEXPLORED) {
            temperature = 0;
            downfall = 0;
            precipitation = TradeMapPrecipitation.NONE;
        }
        precipitation = precipitation == null ? TradeMapPrecipitation.RAIN : precipitation;
        temperature = Math.max(0, Math.min(TradeMapClimate.MAX_QUANTIZED, temperature));
        downfall = Math.max(0, Math.min(TradeMapClimate.MAX_QUANTIZED, downfall));
    }
}
