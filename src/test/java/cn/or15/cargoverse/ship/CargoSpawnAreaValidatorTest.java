package cn.or15.cargoverse.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoSpawnAreaValidatorTest {
    @Test
    void convertsConfiguredBoundsToExactBlockVolume() {
        var volume = CargoSpawnAreaValidator.BlockVolume.from(
            new AABB(-8.0D, 65.0D, -8.0D, 8.0D, 73.0D, 8.0D));

        assertEquals(new BlockPos(-8, 65, -8), volume.origin());
        assertEquals(new Vec3i(16, 8, 16), volume.size());
    }

    @Test
    void templateMustFitEveryConfiguredAxis() {
        AABB bounds = new AABB(-8.0D, 65.0D, -8.0D,
            8.0D, 73.0D, 8.0D);

        assertTrue(CargoSpawnAreaValidator.fits(bounds,
            new Vec3i(16, 8, 16)));
        assertFalse(CargoSpawnAreaValidator.fits(bounds,
            new Vec3i(17, 8, 16)));
        assertFalse(CargoSpawnAreaValidator.fits(bounds,
            new Vec3i(16, 9, 16)));
        assertFalse(CargoSpawnAreaValidator.fits(bounds,
            new Vec3i(16, 8, 17)));
    }
}
