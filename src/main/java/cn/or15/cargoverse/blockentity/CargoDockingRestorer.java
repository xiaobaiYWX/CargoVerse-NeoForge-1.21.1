package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Backoff-driven reconstruction of a persisted cargo docking constraint. */
final class CargoDockingRestorer {
    private static final int MAX_ATTEMPTS = 120;
    private static final long MAX_BACKOFF_TICKS = 20L;

    private final CargoDockingPortBlockEntity connector;
    private final CargoDockingPairingService pairing;
    private CargoDockingEndpointIdentity pending;
    private long nextAttemptTick;
    private int attempts;
    private boolean registrationRestoreScheduled;

    CargoDockingRestorer(CargoDockingPortBlockEntity connector,
                         CargoDockingPairingService pairing) {
        this.connector = connector;
        this.pairing = pairing;
    }

    void load(CargoDockingEndpointIdentity endpoint) {
        this.pending = endpoint;
        this.nextAttemptTick = 0L;
        this.attempts = 0;
    }

    void begin(CargoDockingEndpointIdentity endpoint) {
        this.load(endpoint);
        if (endpoint != null) this.connector.setChanged();
    }

    void scheduleAfterRegistration(ServerLevel level) {
        if (this.pending == null || this.registrationRestoreScheduled) return;
        this.registrationRestoreScheduled = true;
        level.getServer().execute(() -> {
            try {
                if (level.getBlockEntity(this.connector.getBlockPos()) == this.connector) this.process(level);
            } finally {
                this.registrationRestoreScheduled = false;
            }
        });
    }

    boolean process(ServerLevel level) {
        if (this.pending == null) return false;
        CargoDockingPortIndex.register(level, this.connector.getBlockPos());
        long now = level.getGameTime();
        if (now < this.nextAttemptTick) return true;
        CargoDockingEndpointIdentity.Resolution resolution = this.pending.resolve(level);
        if (resolution.status() == CargoDockingEndpointIdentity.Status.INVALID) {
            this.fail();
            return false;
        }
        if (resolution.status() == CargoDockingEndpointIdentity.Status.WAITING) {
            this.retryOrFail(now);
            return this.pending != null;
        }
        if (!this.pairing.restore(level, resolution.port())) {
            this.retryOrFail(now);
            return this.pending != null;
        }
        this.pending = null;
        this.attempts = 0;
        this.connector.setChanged();
        return true;
    }

    CargoDockingEndpointIdentity pendingIdentity() {
        return this.pending;
    }

    private void retryOrFail(long now) {
        if (++this.attempts >= MAX_ATTEMPTS) {
            this.fail();
            return;
        }
        this.nextAttemptTick = now + Math.min(MAX_BACKOFF_TICKS,
            1L << Math.min(this.attempts, 7));
    }

    private void fail() {
        CargoDockingEndpointIdentity failed = this.pending;
        this.pending = null;
        this.attempts = 0;
        this.connector.disableConnectorLocal();
        cn.or15.cargoverse.CargoVerseMod.LOGGER.warn(
            "[CargoDocking] Failed to restore endpoint {} at {}; degrading safely",
            failed, this.connector.getBlockPos());
    }
}
