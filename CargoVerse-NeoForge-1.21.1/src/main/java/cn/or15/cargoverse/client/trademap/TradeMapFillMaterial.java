package cn.or15.cargoverse.client.trademap;

import java.util.Arrays;

/** Immutable, CPU-readable fill image used by background raster jobs. */
final class TradeMapFillMaterial {
    private final int width;
    private final int height;
    private final int[] argbPixels;
    private final int representativeArgb;

    private TradeMapFillMaterial(int width, int height, int[] argbPixels,
                                 int representativeArgb) {
        this.width = width;
        this.height = height;
        this.argbPixels = argbPixels;
        this.representativeArgb = representativeArgb;
    }

    static TradeMapFillMaterial solid(int argb) {
        int opaque = 0xFF000000 | argb & 0x00FFFFFF;
        return new TradeMapFillMaterial(1, 1, new int[] {opaque}, opaque);
    }

    static TradeMapFillMaterial fromArgbPixels(int width, int height, int[] source,
                                                int fallbackArgb) {
        if (width <= 0 || height <= 0 || source.length != width * height) {
            throw new IllegalArgumentException("Invalid trade-map fill texture dimensions");
        }
        int[] pixels = Arrays.copyOf(source, source.length);
        long red = 0L;
        long green = 0L;
        long blue = 0L;
        for (int index = 0; index < pixels.length; index++) {
            int opaque = compositeOver(pixels[index], fallbackArgb);
            pixels[index] = opaque;
            red += opaque >>> 16 & 0xFF;
            green += opaque >>> 8 & 0xFF;
            blue += opaque & 0xFF;
        }
        int count = pixels.length;
        int representative = 0xFF000000
            | (int) (red / count) << 16
            | (int) (green / count) << 8
            | (int) (blue / count);
        return new TradeMapFillMaterial(width, height, pixels, representative);
    }

    int sampleArgb(long globalPixelX, long globalPixelZ) {
        int x = Math.floorMod(globalPixelX, this.width);
        int z = Math.floorMod(globalPixelZ, this.height);
        return this.argbPixels[z * this.width + x];
    }

    int width() {
        return this.width;
    }

    int height() {
        return this.height;
    }

    TradeMapFillMaterial downsample2x() {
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
        return fromArgbPixels(targetWidth, targetHeight, target,
            this.representativeArgb);
    }

    int representativeArgb() {
        return this.representativeArgb;
    }

    private static int average(int first, int second, int third, int fourth) {
        int red = ((first >>> 16 & 0xFF) + (second >>> 16 & 0xFF)
            + (third >>> 16 & 0xFF) + (fourth >>> 16 & 0xFF) + 2) / 4;
        int green = ((first >>> 8 & 0xFF) + (second >>> 8 & 0xFF)
            + (third >>> 8 & 0xFF) + (fourth >>> 8 & 0xFF) + 2) / 4;
        int blue = ((first & 0xFF) + (second & 0xFF)
            + (third & 0xFF) + (fourth & 0xFF) + 2) / 4;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static int compositeOver(int foreground, int background) {
        int alpha = foreground >>> 24;
        if (alpha == 255) return foreground;
        int opaqueBackground = 0xFF000000 | background & 0x00FFFFFF;
        if (alpha == 0) return opaqueBackground;
        int inverse = 255 - alpha;
        int red = ((foreground >>> 16 & 0xFF) * alpha
            + (opaqueBackground >>> 16 & 0xFF) * inverse + 127) / 255;
        int green = ((foreground >>> 8 & 0xFF) * alpha
            + (opaqueBackground >>> 8 & 0xFF) * inverse + 127) / 255;
        int blue = ((foreground & 0xFF) * alpha
            + (opaqueBackground & 0xFF) * inverse + 127) / 255;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
