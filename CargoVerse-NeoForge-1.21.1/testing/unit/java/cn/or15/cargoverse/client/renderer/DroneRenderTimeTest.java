package cn.or15.cargoverse.client.renderer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DroneRenderTimeTest {
    @Test
    void preservesFramesWithinAndAcrossTicksInAnOldWorld() {
        long gameTick = 51_453_929L;
        double first = DroneRenderTime.atFrame(gameTick, 0.25F);
        double second = DroneRenderTime.atFrame(gameTick, 0.75F);
        double third = DroneRenderTime.atFrame(gameTick + 1, 0.25F);

        assertEquals(51_453_929.25D, first);
        assertEquals(0.5D, second - first);
        assertEquals(0.5D, third - second);
    }
}
