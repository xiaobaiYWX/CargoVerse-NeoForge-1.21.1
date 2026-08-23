package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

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
}
