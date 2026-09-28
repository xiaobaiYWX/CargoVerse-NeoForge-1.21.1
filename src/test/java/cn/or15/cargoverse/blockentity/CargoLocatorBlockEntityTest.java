package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoLocatorBlockEntityTest {
    @Test
    void configuredAreaUsesWidthHeightAndDepthOnTheirMatchingAxes() {
        var bounds = CargoLocatorBlockEntity.configuredAreaBounds(
            new BlockPos(10, 64, 20), 0, 1, 0, 12, 7, 18);

        assertEquals(4.0D, bounds.minX);
        assertEquals(65.0D, bounds.minY);
        assertEquals(11.0D, bounds.minZ);
        assertEquals(16.0D, bounds.maxX);
        assertEquals(72.0D, bounds.maxY);
        assertEquals(29.0D, bounds.maxZ);
    }
}
