package cn.or15.cargoverse.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoSpawnAreaValidatorTest {
    @Test
    void oddTemplateIsCenteredOnLocatorBottomFace() {
        var volume = CargoSpawnAreaValidator.templateVolume(
            new BlockPos(10, 65, 20), new Vec3i(5, 3, 7));

        assertEquals(new BlockPos(8, 65, 17), volume.origin());
        assertEquals(new BlockPos(12, 67, 23), volume.end());
        assertEquals(new Vec3i(5, 3, 7), volume.size());
    }

    @Test
    void evenTemplateUsesStableNegativeAxisTieBreak() {
        var volume = CargoSpawnAreaValidator.templateVolume(
            new BlockPos(10, 65, 20), new Vec3i(4, 2, 6));

        assertEquals(new BlockPos(8, 65, 17), volume.origin());
        assertEquals(new BlockPos(11, 66, 22), volume.end());
        assertEquals(new Vec3i(4, 2, 6), volume.size());
    }
}
