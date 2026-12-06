package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock.ConnectorState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoDockingClientAnimationTest {
    @Test
    void onlyLockedStateTurnsTheConnectorNinetyDegrees() {
        assertEquals(0, CargoDockingClientAnimation.targetAngle(ConnectorState.OFF));
        assertEquals(0, CargoDockingClientAnimation.targetAngle(ConnectorState.SEARCHING));
        assertEquals(90, CargoDockingClientAnimation.targetAngle(ConnectorState.CONNECTED));
    }

    @Test
    void lockAndUnlockInterpolateAndDoNotOvershoot() {
        var animation = new CargoDockingClientAnimation();
        animation.tick(ConnectorState.OFF);
        animation.tick(ConnectorState.CONNECTED);
        animation.tick(ConnectorState.CONNECTED);
        assertTrue(animation.angle(1) > 0 && animation.angle(1) < 90);
        for (int i = 0; i < 20; i++) animation.tick(ConnectorState.CONNECTED);
        assertEquals(90, animation.angle(1), 0.0001);
        for (int i = 0; i < 20; i++) animation.tick(ConnectorState.OFF);
        assertEquals(0, animation.angle(1), 0.0001);
    }

    @Test
    void sparksOnceBeforeTheLockStartsTurning() {
        var animation = new CargoDockingClientAnimation();
        for (int i = 0; i < 24; i++) assertFalse(animation.tick(ConnectorState.CONNECTED));

        for (int i = 0; i < 12; i++) assertFalse(animation.tick(ConnectorState.OFF));
        assertFalse(animation.tick(ConnectorState.SEARCHING));
        assertTrue(animation.tick(ConnectorState.CONNECTED));
        assertEquals(0, animation.angle(1));
        for (int i = 0; i < 24; i++) assertFalse(animation.tick(ConnectorState.CONNECTED));

        assertFalse(animation.tick(ConnectorState.OFF));
        assertTrue(animation.tick(ConnectorState.CONNECTED));
        assertFalse(animation.tick(ConnectorState.OFF));
        assertFalse(animation.tick(ConnectorState.SEARCHING));
        assertFalse(animation.tick(ConnectorState.OFF));
    }

    @Test
    void forcedReleaseClearsBothInterpolationEndpoints() {
        var animation = new CargoDockingClientAnimation();
        animation.tick(ConnectorState.CONNECTED);
        assertEquals(90, animation.angle(1));
        animation.snapOpen();
        assertEquals(0, animation.angle(0));
        assertEquals(0, animation.angle(1));
        assertFalse(animation.tick(ConnectorState.OFF));
        assertTrue(animation.tick(ConnectorState.CONNECTED));
    }
}
