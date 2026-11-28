package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock.ConnectorState;
import cn.or15.cargoverse.effect.animation.SimpleLerpedAnimation;

import static cn.or15.cargoverse.block.CargoDockingConnectorTransform.LOCK_ANGLE;
import static cn.or15.cargoverse.block.CargoDockingConnectorTransform.LOCK_TURN_TICKS;

/** A quarter-turn twistlock: searching and idle stay open, connected turns ninety degrees. */
final class CargoDockingClientAnimation {
    private final SimpleLerpedAnimation angle = SimpleLerpedAnimation.linear(0.0D, LOCK_ANGLE / LOCK_TURN_TICKS);
    private ConnectorState previousState;

    /** Signals the start of alignment, one tick before the visible twist begins. */
    boolean tick(ConnectorState state) {
        double target = targetAngle(state);
        ConnectorState before = this.previousState;
        this.previousState = state;
        if (before == null) {
            this.angle.snapTo(target);
            return false;
        }
        if (state == ConnectorState.CONNECTED && before != ConnectorState.CONNECTED) {
            this.angle.snapTo(this.angle.getValue());
            return true;
        }
        this.angle.setTarget(target);
        this.angle.tick();
        return false;
    }

    float angle(float partialTick) {
        return (float) this.angle.getValue(partialTick);
    }

    void snapOpen() {
        this.previousState = ConnectorState.OFF;
        this.angle.snapTo(0);
    }

    static double targetAngle(ConnectorState state) {
        return state == ConnectorState.CONNECTED ? LOCK_ANGLE : 0.0D;
    }
}
