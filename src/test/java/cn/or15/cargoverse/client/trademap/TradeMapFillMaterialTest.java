package cn.or15.cargoverse.client.trademap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeMapFillMaterialTest {
    @Test
    void repeatsInWorldSpaceAcrossPositiveAndNegativeCoordinates() {
        TradeMapFillMaterial material = TradeMapFillMaterial.fromArgbPixels(2, 2,
            new int[] {
                0xFFFF0000, 0xFF00FF00,
                0xFF0000FF, 0xFFFFFFFF
            }, 0xFF000000);

        assertEquals(0xFFFF0000, material.sampleArgb(0, 0));
        assertEquals(0xFFFF0000, material.sampleArgb(2, 2));
        assertEquals(0xFF00FF00, material.sampleArgb(-1, 0));
        assertEquals(0xFF0000FF, material.sampleArgb(0, -1));
    }

    @Test
    void compositesTransparencyOverTheRegionFallback() {
        TradeMapFillMaterial material = TradeMapFillMaterial.fromArgbPixels(1, 1,
            new int[] {0x800000FF}, 0xFFFF0000);

        assertEquals(0xFF7F0080, material.sampleArgb(0, 0));
        assertEquals(0xFF7F0080, material.representativeArgb());
    }

    @Test
    void acceptsTileCompatiblePowerOfTwoDimensions() {
        assertTrue(TradeMapFillMaterials.supportedDimension(32));
        assertTrue(TradeMapFillMaterials.supportedDimension(256));
        assertFalse(TradeMapFillMaterials.supportedDimension(3));
        assertFalse(TradeMapFillMaterials.supportedDimension(512));
    }

    @Test
    void buildsABoxFilteredHalfResolutionLevel() {
        TradeMapFillMaterial material = TradeMapFillMaterial.fromArgbPixels(2, 2,
            new int[] {
                0xFFFF0000, 0xFF00FF00,
                0xFF0000FF, 0xFFFFFFFF
            }, 0xFF000000);

        TradeMapFillMaterial downsampled = material.downsample2x();

        assertEquals(1, downsampled.width());
        assertEquals(1, downsampled.height());
        assertEquals(0xFF808080, downsampled.sampleArgb(0, 0));
    }
}
