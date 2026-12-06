package cn.or15.cargoverse.client.trademap;

import java.util.Arrays;

/** Immutable CPU-readable RGBA texture used by background raster jobs. */
final class TradeMapRgbaTexture {
    private static final TradeMapRgbaTexture MISSING =
        new TradeMapRgbaTexture(1, 1, new int[] {0}, false);

    private final int width;
    private final int height;
    private final int[] argbPixels;
    private final boolean available;

    private TradeMapRgbaTexture(int width, int height, int[] argbPixels,
                                boolean available) {
        this.width = width;
        this.height = height;
        this.argbPixels = argbPixels;
        this.available = available;
    }

    static TradeMapRgbaTexture missing() {
        return MISSING;
    }

    static TradeMapRgbaTexture fromArgbPixels(int width, int height, int[] source) {
        if (width <= 0 || height <= 0 || source.length != width * height) {
            throw new IllegalArgumentException("Invalid trade-map texture dimensions");
        }
        return new TradeMapRgbaTexture(width, height,
            Arrays.copyOf(source, source.length), true);
    }

    int width() { return this.width; }
    int height() { return this.height; }
    boolean available() { return this.available; }

    int sampleScaled(int x, int z, int renderedWidth, int renderedHeight) {
        int sourceX = Math.min(this.width - 1,
            (2 * x + 1) * this.width / (2 * renderedWidth));
        int sourceZ = Math.min(this.height - 1,
            (2 * z + 1) * this.height / (2 * renderedHeight));
        return this.argbPixels[sourceZ * this.width + sourceX];
    }
}
