package cn.or15.cargoverse.client.renderer;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TunnelDeliveryTrackTest {
    @Test
    void sendsThreeRobotsOnTheSameTrackAtSeparateTimes() {
        var track = new TunnelDeliveryTrack(List.of(
            new BlockPos(-1, 0, 0), BlockPos.ZERO, new BlockPos(1, 0, 0), new BlockPos(2, 0, 0)));

        var first = track.sample(0, 0);
        assertEquals(0, first.position().x);
        assertEquals(-90, first.yaw());
        assertNull(track.sample(0, 1));
        assertNull(track.sample(5, 2));
        assertEquals(first, track.sample(5, 1));
        assertEquals(first, track.sample(10, 2));
        assertEquals(3, TunnelDeliveryTrack.ROBOTS_PER_DELIVERY);
        assertFalse(track.finished(19.9));
        assertTrue(track.finished(20));
        assertNull(track.sample(20, 2));
    }

    @Test
    void slopeStartsAtItsLowerOpeningAndFlipsPitchWhenTravelReverses() {
        var blocks = List.of(new BlockPos(-1, 0, 0), BlockPos.ZERO,
            new BlockPos(1, 0, 0), new BlockPos(2, 1, 0), new BlockPos(3, 1, 0),
            new BlockPos(4, 1, 0));
        var ramp = new TunnelDeliveryTrack(blocks).sample(8, 0);
        var down = new TunnelDeliveryTrack(blocks.reversed()).sample(13, 0);
        assertEquals(45.0, ramp.pitch(), 0.01);
        assertEquals(-45.0, down.pitch(), 0.01);
        for (var pose : List.of(ramp, down)) {
            assertEquals(pose.position().x - 1 + TunnelDeliveryTrack.RAIL_HEIGHT, pose.position().y, 1.0E-6);
        }
    }

    @Test
    void turnRoundsTheCenterBetweenItsTwoPorts() {
        var path = List.of(new BlockPos(-1, 0, 0), BlockPos.ZERO, new BlockPos(0, 0, 1));
        var track = new TunnelDeliveryTrack(path);
        var turn = track.sample(2.3, 0);
        assertTrue(turn.position().x > 0.28 && turn.position().x < 0.5);
        assertTrue(turn.position().z > 0.5 && turn.position().z < 0.72);
        assertEquals(TunnelDeliveryTrack.RAIL_HEIGHT, turn.position().y);
        assertNotEquals(track.sample(0, 0).yaw(), turn.yaw());
    }
}
