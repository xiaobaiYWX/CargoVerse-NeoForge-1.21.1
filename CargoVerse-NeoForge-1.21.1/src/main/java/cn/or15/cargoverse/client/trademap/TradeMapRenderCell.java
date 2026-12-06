package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

/** Height-aware semantic cell used only while rasterizing the client map. */
record TradeMapRenderCell(TradeMapFillRegion region, int displayHeight,
                          int minimumHeight, int maximumHeight,
                          int temperatureBand, int downfallBand,
                          TradeMapPrecipitation precipitation) {
    TradeMapRenderCell(TradeMapFillRegion region, int displayHeight,
                       int minimumHeight, int maximumHeight) {
        this(region, displayHeight, minimumHeight, maximumHeight,
            TradeMapClimate.DEFAULT_BAND, TradeMapClimate.DEFAULT_BAND,
            TradeMapPrecipitation.RAIN);
    }

    static TradeMapRenderCell fromSample(TradeMapSample sample) {
        if (sample.region() != TradeMapFillRegion.LAND
            || sample.surfaceY() == TradeMapSample.NO_SURFACE) {
            return withoutSurface(sample.region());
        }
        return new TradeMapRenderCell(sample.region(), sample.surfaceY(),
            sample.surfaceY(), sample.surfaceY(),
            TradeMapClimate.band(sample.temperature()),
            TradeMapClimate.band(sample.downfall()), sample.precipitation());
    }

    static TradeMapRenderCell withoutSurface(TradeMapFillRegion region) {
        return new TradeMapRenderCell(region, TradeMapSample.NO_SURFACE,
            TradeMapSample.NO_SURFACE, TradeMapSample.NO_SURFACE,
            TradeMapClimate.DEFAULT_BAND, TradeMapClimate.DEFAULT_BAND,
            TradeMapPrecipitation.NONE);
    }

    boolean isLand() {
        return this.region == TradeMapFillRegion.LAND
            && this.displayHeight != TradeMapSample.NO_SURFACE;
    }
}
