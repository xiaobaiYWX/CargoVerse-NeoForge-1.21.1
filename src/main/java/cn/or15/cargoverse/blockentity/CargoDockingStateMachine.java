package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import net.minecraft.server.level.ServerLevel;

/** Owns connector search, power-edge, redstone, and visual block-state transitions. */
final class CargoDockingStateMachine {
    static final int SEARCH_DURATION_TICKS = 100;
    private static final long PORT_SEARCH_INTERVAL_TICKS = 5L;
    private final CargoDockingPortBlockEntity port;
    private final CargoDockingPairingService pairing;
    private boolean magnetPoweredLastTick;
    private int searchTicksRemaining;
    private boolean redstonePowered;

    CargoDockingStateMachine(CargoDockingPortBlockEntity port,
                             CargoDockingPairingService pairing) {
        this.port = port;
        this.pairing = pairing;
    }

    void tick(ServerLevel level) {
        CargoDockingPortIndex.register(level, this.port.getBlockPos());
        if (this.port.isPassivePort() && !this.pairing.hasOtherPort()
            && CargoDockingPortIndex.owningGroup(level, this.port.getBlockPos()) == null
            && CargoDockingPortIndex.supportOwner(level, this.port.getBlockPos()) == null) {
            this.port.setPortVisualState(CargoDockingPortVisualState.READY);
        }
        if (this.port.isActiveConnector()) {
            CargoDockingConnectorBlock.ConnectorState state = this.port.connectorState();
            CargoDockingConnectorGroupManager.synchronizeLoadedState(this.port, state);
            state = this.port.connectorState();
            if (state == CargoDockingConnectorBlock.ConnectorState.OFF) {
                if (this.pairing.hasOtherPort() || this.pairing.hasTarget()) this.pairing.reset();
                return;
            }
            if (state == CargoDockingConnectorBlock.ConnectorState.SEARCHING
                && this.pairing.hasOtherPort()) {
                this.port.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
            }
            if (state == CargoDockingConnectorBlock.ConnectorState.CONNECTED
                && !CargoDockingConnectorGroupManager.isPhysicalMain(this.port)) return;
            if (this.pairing.hasLogicalPeer()) {
                if (!this.pairing.hasOtherPort() || !this.pairing.isDockStillValid()) {
                    this.port.suspendPairingForRestore();
                } else {
                    this.pairing.smooth(level);
                    CargoDockingConnectorGroupManager.refreshSupports(this.port);
                }
                return;
            }
        }

        boolean magnetPowered = this.isMagnetPowered();
        if (magnetPowered != this.magnetPoweredLastTick) {
            this.pairing.reset();
            this.magnetPoweredLastTick = magnetPowered;
        }
        if (!this.port.isActiveConnector() && !this.pairing.hasOtherPort()) return;
        if (!this.isMagnetPowered() && !this.pairing.hasPoweredDockPeer()) {
            if (this.pairing.hasOtherPort()) this.pairing.reset();
            else this.pairing.clearTarget();
            return;
        }
        if (this.pairing.hasOtherPort()) {
            this.pairing.smooth(level);
            this.finishSearchTick();
            return;
        }
        if (this.isMagnetPowered()) {
            if (this.pairing.guideCurrentTarget(level)) {
                this.finishSearchTick();
                return;
            }
            if (Math.floorMod(level.getGameTime() + this.port.getBlockPos().asLong(),
                PORT_SEARCH_INTERVAL_TICKS) == 0L) {
                this.pairing.search(level);
                this.pairing.guideCurrentTarget(level);
            }
        }
        this.finishSearchTick();
    }

    void beginSearchLocal() {
        if (!this.port.isActiveConnector() || this.port.getLevel() == null) return;
        this.searchTicksRemaining = SEARCH_DURATION_TICKS;
        this.port.setConnectorState(CargoDockingConnectorBlock.ConnectorState.SEARCHING);
        this.port.setChanged();
    }

    void handleRedstoneSignal(boolean powered) {
        if (!this.port.isActiveConnector() || powered == this.redstonePowered) return;
        this.redstonePowered = powered;
        CargoDockingConnectorGroupManager.reportRedstone(this.port, powered);
        this.port.setChanged();
    }

    void disableConnectorLocal() {
        this.searchTicksRemaining = 0;
        this.pairing.reset();
        this.port.setConnectorState(CargoDockingConnectorBlock.ConnectorState.OFF);
        this.port.setChanged();
    }

    void resetSearchTimerLocal() {
        this.searchTicksRemaining = SEARCH_DURATION_TICKS;
        this.port.setChanged();
    }

    void markConnectedLocal() {
        this.searchTicksRemaining = 0;
        this.magnetPoweredLastTick = true;
        this.port.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
        this.port.setChanged();
    }

    void clearSearchTimer() {
        this.searchTicksRemaining = 0;
    }

    boolean isMagnetPowered() {
        return this.port.isActiveConnector()
            && this.port.connectorState() != CargoDockingConnectorBlock.ConnectorState.OFF;
    }

    int searchTicksRemaining() {
        return this.searchTicksRemaining;
    }

    boolean redstonePowered() {
        return this.redstonePowered;
    }

    void resetRedstonePowered() {
        this.redstonePowered = false;
    }

    void load(int searchTicksRemaining, boolean redstonePowered) {
        this.searchTicksRemaining = Math.max(0,
            Math.min(SEARCH_DURATION_TICKS, searchTicksRemaining));
        this.redstonePowered = redstonePowered;
    }

    private void finishSearchTick() {
        if (!this.port.isActiveConnector()
            || this.port.connectorState() != CargoDockingConnectorBlock.ConnectorState.SEARCHING) return;
        if (this.pairing.hasOtherPort()) {
            this.searchTicksRemaining = 0;
            this.port.setConnectorState(CargoDockingConnectorBlock.ConnectorState.CONNECTED);
            return;
        }
        if (this.pairing.hasTarget()) {
            CargoDockingConnectorGroupManager.refreshSearch(this.port);
        } else if (this.searchTicksRemaining > 0) {
            this.searchTicksRemaining--;
        }
        if (this.searchTicksRemaining <= 0) {
            CargoDockingConnectorGroupManager.searchTimedOut(this.port);
        }
    }
}
