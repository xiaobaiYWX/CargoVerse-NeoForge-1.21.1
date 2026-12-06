package cn.or15.cargoverse.client.trademap;

/** South-facing cartographic extrusion that gives land silhouettes a floating-island side wall. */
final class TradeMapIslandRelief {
    static final int DEPTH_PIXELS = 5;
    private static final int SIDE_BRIGHTNESS_PERCENT = 42;
    private static final int OUTLINE_BRIGHTNESS_PERCENT = 12;

    private TradeMapIslandRelief() {
    }

    static int apply(int landArgb, int depth, boolean outline) {
        if (depth <= 0 || depth > DEPTH_PIXELS) return landArgb;
        int percent = outline ? OUTLINE_BRIGHTNESS_PERCENT : SIDE_BRIGHTNESS_PERCENT;
        int alpha = landArgb >>> 24;
        int red = ((landArgb >>> 16) & 0xFF) * percent / 100;
        int green = ((landArgb >>> 8) & 0xFF) * percent / 100;
        int blue = (landArgb & 0xFF) * percent / 100;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

}
