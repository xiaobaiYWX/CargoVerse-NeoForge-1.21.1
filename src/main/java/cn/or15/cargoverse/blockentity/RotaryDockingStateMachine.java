package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Converts a signed finite Create rotation stroke into docking lifecycle transitions. */
final class RotaryDockingStateMachine {
    private static final float SPEED_EPSILON = 1.0E-3F;
    private final RotaryDockingConnectorBlockEntity connector;
    private final RotaryDockingActuator actuator = new RotaryDockingActuator();
    private final RotaryDockingPairingService pairing;
    private RotaryDockingState state = RotaryDockingState.DISCONNECTED;

    RotaryDockingStateMachine(RotaryDockingConnectorBlockEntity connector,
                              RotaryDockingPairingService pairing) {
        this.connector = connector;
        this.pairing = pairing;
    }

    void tick(ServerLevel level, float signedRpm) {
        RotaryDockingEndpointStatus endpointStatus = this.pairing.trackedEndpointStatus(level);
        if (endpointStatus == RotaryDockingEndpointStatus.WAITING) {
            this.connector.suspendPairingForRestore(level);
            return;
        }
        if (endpointStatus == RotaryDockingEndpointStatus.INVALID) {
            this.pairing.disconnect(level);
            this.setState(this.actuator.fullyEngaged()
                ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED);
        }
        if (this.pairing.abortFailedFinalization(level)) {
            this.setState(this.actuator.fullyEngaged()
                ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED);
            return;
        }

        if (signedRpm > SPEED_EPSILON) {
            this.tickPositive(level, signedRpm);
        } else if (signedRpm < -SPEED_EPSILON) {
            this.tickNegative(level, signedRpm);
        } else if (!this.pairing.isConnected()) {
            if (this.actuator.fullyEngaged() && this.pairing.hasCandidate()) {
                this.pairing.searchAndCapture(level);
                if (this.pairing.canCommit(level) && this.pairing.commit(level)) {
                    this.setState(RotaryDockingState.CONNECTED);
                } else if (this.pairing.finalLockTimedOut(level)) {
                    this.pairing.cancelCandidate(level);
                    this.setState(RotaryDockingState.ENGAGED_EMPTY);
                } else {
                    this.setState(RotaryDockingState.SEARCHING);
                }
            } else if (!this.actuator.fullyEngaged()) {
                this.pairing.cancelCandidate(level);
                this.setState(RotaryDockingState.DISCONNECTED);
            }
        }
    }

    RotaryDockingState state() {
        return this.state;
    }

    double progress() {
        return this.actuator.progress();
    }

    void load(double progress, RotaryDockingRestoreRecord.Phase restorePhase) {
        this.actuator.loadProgress(progress);
        if (restorePhase != null) {
            this.state = restorePhase == RotaryDockingRestoreRecord.Phase.CONNECTED
                ? RotaryDockingState.CONNECTED : RotaryDockingState.SEARCHING;
        } else {
            this.state = this.actuator.fullyEngaged()
                ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED;
        }
    }

    void beginRestore(RotaryDockingRestoreRecord.Phase phase) {
        this.setState(phase == RotaryDockingRestoreRecord.Phase.CONNECTED
            ? RotaryDockingState.CONNECTED : RotaryDockingState.SEARCHING);
    }

    void finishConnectedRestore() {
        this.setState(RotaryDockingState.CONNECTED);
    }

    void finishCandidateRestore() {
        this.setState(RotaryDockingState.SEARCHING);
    }

    void restoreFailed(RotaryDockingRestoreRecord.Phase phase) {
        if (phase == RotaryDockingRestoreRecord.Phase.CONNECTED) {
            this.actuator.loadProgress(1.0D);
            this.setState(RotaryDockingState.ENGAGED_EMPTY);
            return;
        }
        this.setState(this.actuator.fullyEngaged()
            ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED);
    }

    void forceDisconnect(ServerLevel level) {
        this.pairing.disconnect(level);
        this.setState(this.actuator.fullyEngaged()
            ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED);
    }

    private void tickPositive(ServerLevel level, float signedRpm) {
        if (this.pairing.isConnected()) {
            this.actuator.update(signedRpm);
            this.setState(RotaryDockingState.CONNECTED);
            return;
        }
        if (this.pairing.recaptureBlockedUntilReleased()) {
            this.actuator.update(signedRpm);
            this.setState(this.actuator.fullyEngaged()
                ? RotaryDockingState.ENGAGED_EMPTY : RotaryDockingState.DISCONNECTED);
            return;
        }
        if (this.actuator.fullyEngaged()) {
            if (this.pairing.hasCandidate()) {
                this.pairing.searchAndCapture(level);
                if (this.pairing.canCommit(level) && this.pairing.commit(level)) {
                    this.setState(RotaryDockingState.CONNECTED);
                } else if (this.pairing.finalLockTimedOut(level)) {
                    this.pairing.cancelCandidate(level);
                    this.setState(RotaryDockingState.ENGAGED_EMPTY);
                } else {
                    this.setState(RotaryDockingState.SEARCHING);
                }
                return;
            }
            this.setState(RotaryDockingState.ENGAGED_EMPTY);
            return;
        }
        this.setState(RotaryDockingState.SEARCHING);
        this.pairing.searchAndCapture(level);
        this.actuator.update(signedRpm);
        if (!this.actuator.fullyEngaged()) return;
        if (this.pairing.canCommit(level) && this.pairing.commit(level)) {
            this.setState(RotaryDockingState.CONNECTED);
        } else if (this.pairing.finalLockTimedOut(level)) {
            this.pairing.cancelCandidate(level);
            this.setState(RotaryDockingState.ENGAGED_EMPTY);
        } else {
            this.setState(this.pairing.hasCandidate()
                ? RotaryDockingState.SEARCHING : RotaryDockingState.ENGAGED_EMPTY);
        }
    }

    private void tickNegative(ServerLevel level, float signedRpm) {
        this.pairing.cancelCandidate(level);
        this.actuator.update(signedRpm);
        if (this.pairing.isConnected()) {
            if (this.actuator.fullyReleased()) {
                this.pairing.disconnect(level);
                this.pairing.onFullyReleased();
                this.setState(RotaryDockingState.DISCONNECTED);
            } else {
                this.setState(RotaryDockingState.UNLOCKING);
            }
        } else {
            if (this.actuator.fullyReleased()) this.pairing.onFullyReleased();
            this.setState(RotaryDockingState.DISCONNECTED);
        }
    }

    private void setState(RotaryDockingState next) {
        if (this.state == next) return;
        this.state = next;
        this.connector.onDockingStateChanged(next);
    }
}
