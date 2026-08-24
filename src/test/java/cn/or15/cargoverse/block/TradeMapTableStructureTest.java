package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TradeMapTableStructureTest {
    @Test
    void acceptsOnlyCompleteSupportedSquares() {
        for (int size = 2; size <= 5; size++) {
            assertTrue(TradeMapTableStructure.isSupportedSquare(
                size, size, size * size));
        }
        assertFalse(TradeMapTableStructure.isSupportedSquare(1, 1, 1));
        assertFalse(TradeMapTableStructure.isSupportedSquare(6, 6, 36));
        assertFalse(TradeMapTableStructure.isSupportedSquare(3, 4, 12));
        assertFalse(TradeMapTableStructure.isSupportedSquare(4, 4, 15));
        assertFalse(TradeMapTableStructure.isSupportedSquare(4, 4, 17));
    }

    @Test
    void everyFacingHasAnOrthogonalScreenFrame() {
        for (Direction front : Direction.values()) {
            Direction right = TradeMapTableOrientation.right(front);
            Direction down = TradeMapTableOrientation.down(front);
            assertNotEquals(front.getAxis(), right.getAxis());
            assertNotEquals(front.getAxis(), down.getAxis());
            assertNotEquals(right.getAxis(), down.getAxis());
        }
    }

    @Test
    void verticalFacesKeepMapNorthAtTheTop() {
        assertEquals(Direction.EAST, TradeMapTableOrientation.right(Direction.UP));
        assertEquals(Direction.SOUTH, TradeMapTableOrientation.down(Direction.UP));
        assertEquals(Direction.WEST, TradeMapTableOrientation.right(Direction.DOWN));
        assertEquals(Direction.SOUTH, TradeMapTableOrientation.down(Direction.DOWN));
    }

    @Test
    void cachedLayoutValidationRejectsMissingAndAttachedMembers() {
        BlockPos controller = new BlockPos(10, 20, 30);
        TradeMapTableStructure structure = new TradeMapTableStructure(controller,
            Direction.NORTH, Direction.EAST, Direction.DOWN, 3,
            Vec3.atCenterOf(controller), new AABB(controller));
        Set<BlockPos> members = new HashSet<>();
        for (int v = 0; v < 3; v++) {
            for (int u = 0; u < 3; u++) {
                members.add(controller.relative(Direction.EAST, u)
                    .relative(Direction.DOWN, v));
            }
        }

        assertTrue(structure.matchesExpectedLayout(members::contains));
        BlockPos missing = controller.relative(Direction.EAST)
            .relative(Direction.DOWN);
        members.remove(missing);
        assertFalse(structure.matchesExpectedLayout(members::contains));
        members.add(missing);
        members.add(controller.relative(Direction.EAST, 3));
        assertFalse(structure.matchesExpectedLayout(members::contains));
    }
}
