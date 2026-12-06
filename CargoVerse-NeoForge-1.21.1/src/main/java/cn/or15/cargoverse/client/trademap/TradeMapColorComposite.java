package cn.or15.cargoverse.client.trademap;

/** Shared straight-alpha compositing for CPU-side map raster layers. */
final class TradeMapColorComposite {
    private TradeMapColorComposite() {
    }

    static int over(int foreground, int background) {
        int alpha = foreground >>> 24;
        if (alpha == 0) return background;
        if (alpha == 255) return foreground;
        int inverse = 255 - alpha;
        int red = (((foreground >>> 16) & 0xFF) * alpha
            + ((background >>> 16) & 0xFF) * inverse + 127) / 255;
        int green = (((foreground >>> 8) & 0xFF) * alpha
            + ((background >>> 8) & 0xFF) * inverse + 127) / 255;
        int blue = ((foreground & 0xFF) * alpha
            + (background & 0xFF) * inverse + 127) / 255;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
