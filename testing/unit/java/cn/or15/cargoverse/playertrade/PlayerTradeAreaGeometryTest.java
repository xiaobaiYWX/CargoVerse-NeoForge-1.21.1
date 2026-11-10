package cn.or15.cargoverse.playertrade;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTradeAreaGeometryTest {
    private BlockPos[] square(int side) {
        var main = new BlockPos(-7, 80, -11);
        return new BlockPos[]{main, main.east(side), main.south(side), main.east(side).south(side)};
    }
    @Test void mainCornerStaysOnGroundAndHeightUsesTheExistingHalfSideRule() {
        var corners = square(5);
        assertTrue(PlayerTradeAreaGeometry.isSquare(corners));
        var bounds = PlayerTradeAreaGeometry.bounds(corners);
        assertEquals(80, bounds.minY); assertEquals(83, bounds.maxY);
        assertEquals(-6.5, bounds.minX); assertEquals(-1.5, bounds.maxX);
        assertEquals(-10.5, bounds.minZ); assertEquals(-5.5, bounds.maxZ);
    }
    @Test void onlyUniqueSameHeightSquaresWithinTheEstablishedLimitsAreAccepted() {
        assertTrue(PlayerTradeAreaGeometry.isSquare(square(2)));
        assertTrue(PlayerTradeAreaGeometry.isSquare(square(18)));
        assertFalse(PlayerTradeAreaGeometry.isSquare(square(1)));
        assertFalse(PlayerTradeAreaGeometry.isSquare(square(19)));
        var raised = square(4); raised[0] = raised[0].above(2);
        assertFalse(PlayerTradeAreaGeometry.isSquare(raised), "Visual mast height must not become a logical corner");
        var duplicate = square(4); duplicate[3] = duplicate[0];
        assertFalse(PlayerTradeAreaGeometry.isSquare(duplicate));
        var rectangle = square(4); rectangle[3] = rectangle[3].east();
        assertFalse(PlayerTradeAreaGeometry.isSquare(rectangle));
    }
}
