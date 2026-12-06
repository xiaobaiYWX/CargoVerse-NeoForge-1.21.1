package cn.or15.cargoverse.client.trademap;

import java.util.Arrays;

/** Seamless RGBA overlay that preserves transparency over the parchment base. */
final class TradeMapPatternMaterial {
    private static final TradeMapPatternMaterial TRANSPARENT =
        new TradeMapPatternMaterial(1, 1, new int[] {0});

    private final int width;
    private final int height;
    private final int[] argbPixels;

    private TradeMapPatternMaterial(int width, int height, int[] argbPixels) {
        this.width = width;
        this.height = height;
        this.argbPixels = argbPixels;
    }

    static TradeMapPatternMaterial transparent() {
        return TRANSPARENT;
    }

    static TradeMapPatternMaterial fromArgbPixels(int width, int height, int[] source) {
        if (width <= 0 || height <= 0 || source.length != width * height) {
            throw new IllegalArgumentException("Invalid trade-map pattern dimensions");
        }
        return new TradeMapPatternMaterial(width, height, Arrays.copyOf(source, source.length));
    }

    int sampleArgb(long globalPixelX, long globalPixelZ) {
        int x = Math.floorMod(globalPixelX, this.width);
        int z = Math.floorMod(globalPixelZ, this.height);
        return this.argbPixels[z * this.width + x];
    }

    TradeMapPatternMaterial downsample2x() {
        if (this.width == 1 && this.height == 1) return this;
        int targetWidth = Math.max(1, this.width / 2);
        int targetHeight = Math.max(1, this.height / 2);
        int[] target = new int[targetWidth * targetHeight];
        for (int z = 0; z < targetHeight; z++) {
            for (int x = 0; x < targetWidth; x++) {
                int x0 = Math.min(this.width - 1, x * 2);
                int x1 = Math.min(this.width - 1, x0 + 1);
                int z0 = Math.min(this.height - 1, z * 2);
                int z1 = Math.min(this.height - 1, z0 + 1);
                target[z * targetWidth + x] = average(
                    this.argbPixels[z0 * this.width + x0],
                    this.argbPixels[z0 * this.width + x1],
                    this.argbPixels[z1 * this.width + x0],
                    this.argbPixels[z1 * this.width + x1]);
            }
        }
        return fromArgbPixels(targetWidth, targetHeight, target);
    }

    private static int average(int a, int b, int c, int d) {
        int alpha = ((a >>> 24) + (b >>> 24) + (c >>> 24) + (d >>> 24) + 2) / 4;
        int red = ((a >>> 16 & 255) + (b >>> 16 & 255)
            + (c >>> 16 & 255) + (d >>> 16 & 255) + 2) / 4;
        int green = ((a >>> 8 & 255) + (b >>> 8 & 255)
            + (c >>> 8 & 255) + (d >>> 8 & 255) + 2) / 4;
        int blue = ((a & 255) + (b & 255) + (c & 255) + (d & 255) + 2) / 4;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
