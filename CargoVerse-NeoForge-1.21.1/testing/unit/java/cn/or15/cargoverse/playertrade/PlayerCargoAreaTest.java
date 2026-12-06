package cn.or15.cargoverse.playertrade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerCargoAreaTest {
    @Test void everyFacingHasAnExactVolumeBehindTheTerminalAndOutsideItsBody() {
        var pos = new BlockPos(101, 42, -307);
        for (var facing : Direction.Plane.HORIZONTAL) for (var alignment : PlayerCargoArea.Alignment.values()) {
            var box = PlayerCargoArea.bounds(pos, facing, alignment);
            assertEquals(16, box.getXsize()); assertEquals(16, box.getZsize()); assertEquals(8, box.getYsize());
            assertEquals(pos.getY(), box.minY);
            var front = pos.getCenter().add(facing.getStepX()*3, 0, facing.getStepZ()*3);
            assertFalse(box.contains(front));
            var back = facing.getOpposite();
            double projection = box.getCenter().subtract(Vec3.atLowerCornerOf(pos)).dot(new Vec3(back.getStepX(),0,back.getStepZ()));
            assertTrue(projection >= 9 && projection <= 10);
        }
    }
    @Test void alignmentUsesTheViewedModelEdgesAndCentresTheDefault() {
        var left = PlayerCargoArea.bounds(BlockPos.ZERO, Direction.NORTH, PlayerCargoArea.Alignment.LEFT);
        var right = PlayerCargoArea.bounds(BlockPos.ZERO, Direction.NORTH, PlayerCargoArea.Alignment.RIGHT);
        var center = PlayerCargoArea.bounds(BlockPos.ZERO, Direction.NORTH, PlayerCargoArea.Alignment.CENTER);
        assertEquals(2, left.maxX); assertEquals(-1, right.minX); assertEquals(.5, center.getCenter().x);
        assertEquals(2, center.minZ); assertEquals(18, center.maxZ);
        assertEquals(PlayerCargoArea.Alignment.CENTER, PlayerCargoArea.Alignment.read("unknown"));
    }
}
