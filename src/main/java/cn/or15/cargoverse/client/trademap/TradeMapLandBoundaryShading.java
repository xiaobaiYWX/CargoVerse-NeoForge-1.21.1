package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

/** Connected, land-only inward shading derived from the surrounding region mask. */
final class TradeMapLandBoundaryShading {
    static final int TRANSITION_PIXELS = 2;
    static final int MAX_SHADED_DISTANCE = 1 + TRANSITION_PIXELS;
    private static final int BOUNDARY_BRIGHTNESS_PERCENT = 8;
    private static final int TRANSITION_BRIGHTNESS_PERCENT = 68;

    private TradeMapLandBoundaryShading() {
    }

    static int apply(TradeMapFillRegion region, int argb, int distanceToNonLand) {
        if (region != TradeMapFillRegion.LAND) return argb;
        if (distanceToNonLand == 1) return scaleBrightness(argb, BOUNDARY_BRIGHTNESS_PERCENT);
        if (distanceToNonLand > 1 && distanceToNonLand <= MAX_SHADED_DISTANCE) {
            return scaleBrightness(argb, TRANSITION_BRIGHTNESS_PERCENT);
        }
        return argb;
    }

    private static int scaleBrightness(int argb, int percent) {
        int alpha = argb >>> 24;
        int red = ((argb >>> 16) & 0xFF) * percent / 100;
        int green = ((argb >>> 8) & 0xFF) * percent / 100;
        int blue = (argb & 0xFF) * percent / 100;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
