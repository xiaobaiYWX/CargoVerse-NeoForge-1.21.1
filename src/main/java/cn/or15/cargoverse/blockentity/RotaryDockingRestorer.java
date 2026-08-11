package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Bounded, backoff-driven restoration of serialized heavy docking identities. */
final class RotaryDockingRestorer {
    private static final int MAX_ATTEMPTS = 120;
    private static final long MAX_BACKOFF_TICKS = 200L;

    private final RotaryDockingConnectorBlockEntity connector;
    private final RotaryDockingPairingService pairing;
    private final RotaryDockingStateMachine stateMachine;
    private RotaryDockingRestoreRecord pending;
    private long nextAttemptTick;
    private int attempts;

    RotaryDockingRestorer(RotaryDockingConnectorBlockEntity connector,
                          RotaryDockingPairingService pairing,
                          RotaryDockingStateMachine stateMachine) {
        this.connector = connector;
        this.pairing = pairing;
        this.stateMachine = stateMachine;
    }

    void load(RotaryDockingRestoreRecord record) {
        this.pending = record;
        this.nextAttemptTick = 0L;
        this.attempts = 0;
    }

    void begin(RotaryDockingRestoreRecord record) {
        this.load(record);
        if (record != null) this.stateMachine.beginRestore(record.phase());
        this.connector.onPairingIdentityChanged();
    }

    boolean process(ServerLevel level) {
        if (this.pending == null) return false;
        long gameTime = level.getGameTime();
        if (gameTime < this.nextAttemptTick) return true;
        RotaryDockingEndpointIdentity.Resolution resolution = this.pending.endpoint().resolve(level);
        if (resolution.status() == RotaryDockingEndpointIdentity.Status.INVALID) {
            this.fail(level);
            return false;
        }
        if (resolution.status() == RotaryDockingEndpointIdentity.Status.WAITING) {
            this.retryOrFail(level, gameTime);
            return this.pending != null;
        }
        boolean restored = this.pending.phase() == RotaryDockingRestoreRecord.Phase.CONNECTED
            ? this.pairing.restoreConnected(level, resolution.point())
            : this.pairing.restoreCandidate(level, resolution.point());
        if (!restored) {
            this.retryOrFail(level, gameTime);
            return this.pending != null;
        }
        RotaryDockingRestoreRecord.Phase restoredPhase = this.pending.phase();
        this.pending = null;
        this.attempts = 0;
        if (restoredPhase == RotaryDockingRestoreRecord.Phase.CONNECTED) {
            this.stateMachine.finishConnectedRestore();
        } else {
            this.stateMachine.finishCandidateRestore();
        }
        this.connector.onPairingIdentityChanged();
        return true;
    }

    RotaryDockingRestoreRecord pendingRecord() {
        return this.pending;
    }

    private void retryOrFail(ServerLevel level, long gameTime) {
        if (++this.attempts >= MAX_ATTEMPTS) {
            this.fail(level);
            return;
        }
        long delay = Math.min(MAX_BACKOFF_TICKS, 1L << Math.min(this.attempts, 7));
        this.nextAttemptTick = gameTime + delay;
    }

    private void fail(ServerLevel level) {
        RotaryDockingRestoreRecord failed = this.pending;
        this.pairing.disconnect(level);
        this.pending = null;
        this.attempts = 0;
        if (failed != null) {
            cn.or15.cargoverse.CargoVerseMod.LOGGER.warn(
                "[HeavyDocking] Failed to restore {} endpoint {} at {}; degrading safely",
                failed.phase(), failed.endpoint(), this.connector.getBlockPos());
            this.stateMachine.restoreFailed(failed.phase());
        }
        this.connector.onPairingIdentityChanged();
    }
}
