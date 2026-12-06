package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.trademap.TradeMapFillRegion;

/** Uniform color treatment applied to the shared parchment image for one region. */
record TradeMapFillAdjustment(int tintArgb, int tintStrengthPercent,
                              int brightnessPercent, int saturationPercent) {
    private static final TradeMapFillAdjustment UNEXPLORED =
        new TradeMapFillAdjustment(0xFFFFFFFF, 0, 100, 100);
    private static final TradeMapFillAdjustment VOID =
        new TradeMapFillAdjustment(0xFF3D3545, 70, 65, 45);
    private static final TradeMapFillAdjustment WATER =
        new TradeMapFillAdjustment(0xFFFFFFFF, 0, 100, 100);
    private static final TradeMapFillAdjustment LAVA =
        new TradeMapFillAdjustment(0xFFB84A2B, 65, 98, 92);
    private static final TradeMapFillAdjustment LAND =
        new TradeMapFillAdjustment(0xFFC58B35, 45, 100, 82);

    TradeMapFillAdjustment {
        if (tintStrengthPercent < 0 || tintStrengthPercent > 100
            || brightnessPercent < 0 || brightnessPercent > 200
            || saturationPercent < 0 || saturationPercent > 200) {
            throw new IllegalArgumentException("Invalid trade-map fill adjustment");
        }
    }

    static TradeMapFillAdjustment forRegion(TradeMapFillRegion region) {
        return switch (region) {
            case UNEXPLORED -> UNEXPLORED;
            case VOID -> VOID;
            case WATER -> WATER;
            case LAVA -> LAVA;
            case LAND -> LAND;
        };
    }

    int apply(int argb) {
        int red = argb >>> 16 & 0xFF;
        int green = argb >>> 8 & 0xFF;
        int blue = argb & 0xFF;
        int inverseTint = 100 - this.tintStrengthPercent;
        red = (red * inverseTint + (this.tintArgb >>> 16 & 0xFF)
            * this.tintStrengthPercent + 50) / 100;
        green = (green * inverseTint + (this.tintArgb >>> 8 & 0xFF)
            * this.tintStrengthPercent + 50) / 100;
        blue = (blue * inverseTint + (this.tintArgb & 0xFF)
            * this.tintStrengthPercent + 50) / 100;

        int luminance = (red * 54 + green * 183 + blue * 19) >> 8;
        red = clamp(luminance + (red - luminance) * this.saturationPercent / 100);
        green = clamp(luminance + (green - luminance) * this.saturationPercent / 100);
        blue = clamp(luminance + (blue - luminance) * this.saturationPercent / 100);

        red = clamp(red * this.brightnessPercent / 100);
        green = clamp(green * this.brightnessPercent / 100);
        blue = clamp(blue * this.brightnessPercent / 100);
        return argb & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
