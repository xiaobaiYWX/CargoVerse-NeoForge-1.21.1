package cn.or15.cargoverse.client.trademap;

/** Stable absolute-height bands. Slope lighting is deliberately not applied. */
final class TradeMapHeightShading {
    static final int CLIFF_THRESHOLD_BLOCKS = 50;
    private static final int BRIGHTNESS_BAND_HEIGHT_BLOCKS = 100;
    private static final int BASE_BRIGHTNESS_PERCENT = 52;
    private static final int BRIGHTNESS_PER_LAYER_PERCENT = 5;
    private static final int MIN_BRIGHTNESS_PERCENT = 28;
    private static final int MAX_BRIGHTNESS_PERCENT = 100;
    private TradeMapHeightShading() {
    }

    static int apply(int argb, int surfaceY) {
        if (surfaceY == TradeMapSample.NO_SURFACE) return argb;
        int heightLayer = Math.floorDiv(surfaceY, BRIGHTNESS_BAND_HEIGHT_BLOCKS);
        int brightnessPercent = BASE_BRIGHTNESS_PERCENT
            + heightLayer * BRIGHTNESS_PER_LAYER_PERCENT;
        brightnessPercent = Math.max(MIN_BRIGHTNESS_PERCENT,
            Math.min(MAX_BRIGHTNESS_PERCENT, brightnessPercent));
        return scaleBrightness(argb, brightnessPercent);
    }

    private static int scaleBrightness(int argb, int percent) {
        int alpha = argb >>> 24;
        int red = (argb >>> 16 & 0xFF) * percent / 100;
        int green = (argb >>> 8 & 0xFF) * percent / 100;
        int blue = (argb & 0xFF) * percent / 100;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
