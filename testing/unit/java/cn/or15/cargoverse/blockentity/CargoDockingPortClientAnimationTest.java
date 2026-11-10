package cn.or15.cargoverse.blockentity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingPortClientAnimationTest {
    @Test
    void idlePortIsOpenAndBothLockingStatesTargetClosed() {
        assertEquals(1.0D, CargoDockingPortClientAnimation.targetOpenness(
            CargoDockingPortVisualState.READY));
        assertEquals(0.0D, CargoDockingPortClientAnimation.targetOpenness(
            CargoDockingPortVisualState.CLOSING));
        assertEquals(0.0D, CargoDockingPortClientAnimation.targetOpenness(
            CargoDockingPortVisualState.NORMAL));
        assertEquals(15.0D, CargoDockingPortClientAnimation.READY_ANGLE);
    }
}
