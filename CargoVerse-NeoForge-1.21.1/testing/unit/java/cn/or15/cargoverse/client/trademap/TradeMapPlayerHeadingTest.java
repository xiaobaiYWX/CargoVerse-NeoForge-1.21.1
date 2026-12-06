package cn.or15.cargoverse.client.trademap;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TradeMapPlayerHeadingTest {
    @Test void northFacingArtworkMapsWorldCardinalsToClockwiseScreenRotation() {
        assertEquals(0, TradeMapPlayerHeading.degrees(new Vec3(0, 0, -1), 10));
        assertEquals(90, TradeMapPlayerHeading.degrees(new Vec3(1, 0, 0), 10));
        assertEquals(180, TradeMapPlayerHeading.degrees(new Vec3(0, 0, 1), 10));
        assertEquals(-90, TradeMapPlayerHeading.degrees(new Vec3(-1, 0, 0), 10));
        assertEquals(45, TradeMapPlayerHeading.degrees(new Vec3(1, 0, -1), 10));
    }

    @Test void alreadyTransformedDirectionDoesNotNeedAnotherVehicleYaw() {
        var world = new Quaterniond().rotationY(-Math.PI / 2).transform(new Vector3d(0, 0, -1));
        assertEquals(90, TradeMapPlayerHeading.degrees(new Vec3(world.x, world.y, world.z), 0), 0.00001F);
        world = new Quaterniond().rotationZ(Math.PI).transform(new Vector3d(1, 0, 0));
        assertEquals(-90, TradeMapPlayerHeading.degrees(new Vec3(world.x, world.y, world.z), 0), 0.00001F);
    }

    @Test void undefinedHorizontalDirectionKeepsPreviousHeading() {
        for (var direction : new Vec3[]{Vec3.ZERO, new Vec3(0, 1, 0), new Vec3(0, -1, 0),
            new Vec3(Double.NaN, 0, 1), new Vec3(1, 0, Double.POSITIVE_INFINITY)}) {
            assertEquals(73, TradeMapPlayerHeading.degrees(direction, 73));
        }
    }
}
