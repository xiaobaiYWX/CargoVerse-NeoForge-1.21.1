package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeMapFillMaterialPyramidTest {
    @Test
    void samplesAnOverrideAtItsWorldSpacePixelDensity() {
        TradeMapFillMaterial base = solidImage(4, 4, 0xFFFF0000);
        TradeMapFillMaterial lod1 = TradeMapFillMaterial.fromArgbPixels(2, 2,
            new int[] {
                0xFF112233, 0xFF445566,
                0xFF778899, 0xFFAABBCC
            }, 0xFF000000);
        TradeMapFillMaterialPyramid pyramid = TradeMapFillMaterialPyramid.withOverrides(
            base, new TradeMapFillMaterial[] {null, lod1}, 1);

        assertEquals(0xFF112233, pyramid.sampleArgb(0, 0, 1));
        assertEquals(0xFF445566, pyramid.sampleArgb(2, 0, 1));
        assertEquals(0xFF445566, pyramid.sampleArgb(-1, 0, 1));
        assertEquals(0xFFAABBCC, pyramid.sampleArgb(-1, -1, 1));
    }

    @Test
    void generatesMissingLevelsAndRejectsWrongSizedOverrides() {
        TradeMapFillMaterial base = TradeMapFillMaterial.fromArgbPixels(2, 2,
            new int[] {
                0xFFFF0000, 0xFF00FF00,
                0xFF0000FF, 0xFFFFFFFF
            }, 0xFF000000);
        TradeMapFillMaterial wrongSize = solidImage(2, 2, 0xFF010203);
        TradeMapFillMaterialPyramid pyramid = TradeMapFillMaterialPyramid.withOverrides(
            base, new TradeMapFillMaterial[] {null, wrongSize}, 1);

        assertEquals(1, pyramid.level(1).width());
        assertEquals(1, pyramid.level(1).height());
        assertEquals(0xFF808080, pyramid.sampleArgb(0, 0, 1));
    }

    private static TradeMapFillMaterial solidImage(int width, int height, int argb) {
        int[] pixels = new int[width * height];
        Arrays.fill(pixels, argb);
        return TradeMapFillMaterial.fromArgbPixels(width, height, pixels, argb);
    }
}
