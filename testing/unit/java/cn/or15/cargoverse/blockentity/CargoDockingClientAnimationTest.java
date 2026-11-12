package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock.ConnectorState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertTrue(animation.angle(1) > 0 && animation.angle(1) < 90);
        for (int i = 0; i < 20; i++) animation.tick(ConnectorState.CONNECTED);
        assertEquals(90, animation.angle(1), 0.0001);
        for (int i = 0; i < 20; i++) animation.tick(ConnectorState.OFF);
        assertEquals(0, animation.angle(1), 0.0001);
    }
}
