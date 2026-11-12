package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.effect.animation.SimpleLerpedAnimation;

/** A quarter-turn twistlock: searching and idle stay open, connected turns ninety degrees. */
final class CargoDockingClientAnimation {
    private final SimpleLerpedAnimation angle = SimpleLerpedAnimation.linear(0.0D, 90.0D / 12.0D);
    private boolean initialized;

    void tick(CargoDockingConnectorBlock.ConnectorState state) {
        double target = targetAngle(state);
        if (!this.initialized) {
            this.angle.snapTo(target);
            this.initialized = true;
        }
        this.angle.setTarget(target);
        this.angle.tick();
    }

    float angle(float partialTick) {
        return (float) this.angle.getValue(partialTick);
    }

    static double targetAngle(CargoDockingConnectorBlock.ConnectorState state) {
        return state == CargoDockingConnectorBlock.ConnectorState.CONNECTED ? 90.0D : 0.0D;
    }
}
