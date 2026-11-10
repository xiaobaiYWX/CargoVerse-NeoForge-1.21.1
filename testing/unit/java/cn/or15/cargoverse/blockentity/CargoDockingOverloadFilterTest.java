package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingOverloadFilterTest {
    @Test
    void oneSolverSpikeDoesNotBreakAndOnlyThreeConsecutiveOverloadsTrigger() {
        CargoDockingConnectorGroupManager.LoadTarget target = target();

        assertFalse(target.recordLoadRatio(1.8D));
        assertFalse(target.recordLoadRatio(0.8D));
        assertFalse(target.recordLoadRatio(1.1D));
        assertFalse(target.recordLoadRatio(1.2D));
        assertTrue(target.recordLoadRatio(1.3D));
    }

    @Test
    void invalidSampleResetsTheConsecutiveCounter() {
        CargoDockingConnectorGroupManager.LoadTarget target = target();

        assertFalse(target.recordLoadRatio(2.0D));
        assertFalse(target.recordLoadRatio(2.0D));
        assertFalse(target.recordLoadRatio(Double.NaN));
        assertFalse(target.recordLoadRatio(2.0D));
        assertFalse(target.recordLoadRatio(2.0D));
        assertTrue(target.recordLoadRatio(2.0D));
    }

    private static CargoDockingConnectorGroupManager.LoadTarget target() {
        return new CargoDockingConnectorGroupManager.LoadTarget(
            new CargoDockingGroupKey(UUID.randomUUID(), "test"), UUID.randomUUID(),
            null, 1, 0L);
    }
}
