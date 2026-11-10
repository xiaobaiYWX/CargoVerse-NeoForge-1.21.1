package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CargoDockingClientAnimationTest {
    @Test
    void authoredStatesMapToOneSharedPoseTimeline() {
        assertEquals(0.0D, CargoDockingClientAnimation.targetPose(
            CargoDockingConnectorBlock.ConnectorState.OFF));
        assertEquals(1.0D, CargoDockingClientAnimation.targetPose(
            CargoDockingConnectorBlock.ConnectorState.SEARCHING));
        assertEquals(2.0D, CargoDockingClientAnimation.targetPose(
            CargoDockingConnectorBlock.ConnectorState.CONNECTED));

        assertEquals(0.0D, CargoDockingClientAnimation.lockOffsetAt(0.0D));
        assertEquals(14.0D / 16.0D, CargoDockingClientAnimation.lockOffsetAt(1.0D));
        assertEquals(5.0D / 16.0D, CargoDockingClientAnimation.lockOffsetAt(2.0D));
    }

    @Test
    void lockAndHandlesReachEachAuthoredKeyframeTogether() {
        assertEquals(0.0D, CargoDockingClientAnimation.handleAngleAt(0.0D));
        assertEquals(90.0D, CargoDockingClientAnimation.handleAngleAt(1.0D));
        assertEquals(180.0D, CargoDockingClientAnimation.handleAngleAt(2.0D));
        assertEquals(7.0D / 16.0D, CargoDockingClientAnimation.lockOffsetAt(0.5D));
        assertEquals(19.0D / 32.0D, CargoDockingClientAnimation.lockOffsetAt(1.5D));
    }
}
