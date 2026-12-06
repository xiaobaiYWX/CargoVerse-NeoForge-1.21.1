package cn.or15.cargoverse.client.trademap;

/** South-facing, height-dependent drop shadow used to lift islands from the map. */
final class TradeMapHeightShadow {
    static final int GROUND_HEIGHT = 64;
    static final int HEIGHT_BLOCKS_PER_PIXEL = 16;
    static final int MIN_OFFSET_PIXELS = 5;
    static final int MAX_OFFSET_PIXELS = 20;
    private static final int SHADOW_ALPHA_PERCENT = 22;

    private TradeMapHeightShadow() {
    }

    static int offsetPixels(int surfaceY, int lodFactor) {
        if (surfaceY == TradeMapSample.NO_SURFACE) return 0;
        int heightOffset = Math.max(0, surfaceY - GROUND_HEIGHT)
            / HEIGHT_BLOCKS_PER_PIXEL;
        int fullResolutionOffset = Math.min(MAX_OFFSET_PIXELS,
            MIN_OFFSET_PIXELS + heightOffset);
        int safeFactor = Math.max(1, lodFactor);
        return (fullResolutionOffset + safeFactor - 1) / safeFactor;
    }

    static int apply(int argb) {
        int retainedPercent = 100 - SHADOW_ALPHA_PERCENT;
        int alpha = argb >>> 24;
        int red = (argb >>> 16 & 0xFF) * retainedPercent / 100;
        int green = (argb >>> 8 & 0xFF) * retainedPercent / 100;
        int blue = (argb & 0xFF) * retainedPercent / 100;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
