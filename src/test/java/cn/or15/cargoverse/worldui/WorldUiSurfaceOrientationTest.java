package cn.or15.cargoverse.worldui;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Instrument surface axes stay independent of map-table placement. */
class WorldUiSurfaceOrientationTest {
    @Test void everyInstrumentTestFacingHasAnOrthogonalScreenFrame() {
        for (Direction front : Direction.values()) {
            Direction right = WorldUiSurfaceOrientation.right(front);
            Direction down = WorldUiSurfaceOrientation.down(front);
            assertNotEquals(front.getAxis(), right.getAxis());
            assertNotEquals(front.getAxis(), down.getAxis());
            assertNotEquals(right.getAxis(), down.getAxis());
        }
    }

    @Test void horizontalInstrumentTestFacesKeepStableAxes() {
        assertEquals(Direction.EAST, WorldUiSurfaceOrientation.right(Direction.UP));
        assertEquals(Direction.SOUTH, WorldUiSurfaceOrientation.down(Direction.UP));
        assertEquals(Direction.WEST, WorldUiSurfaceOrientation.right(Direction.DOWN));
        assertEquals(Direction.SOUTH, WorldUiSurfaceOrientation.down(Direction.DOWN));
    }
}
