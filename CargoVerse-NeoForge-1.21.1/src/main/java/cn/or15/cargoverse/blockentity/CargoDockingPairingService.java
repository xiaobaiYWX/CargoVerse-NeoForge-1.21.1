package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.directionsOpposed;
import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.tipDistance;
import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.tipsWithin;

/** Finds, guides, connects, validates, and disconnects docking port pairs. */
final class CargoDockingPairingService {
    static final double LOCK_DISTANCE = 0.20D;
    static final double RESTORE_DISTANCE = 0.25D;
    static final double MAGNET_PAIR_DISTANCE = 3.0D;
    private final CargoDockingPortBlockEntity port;
    private final CargoDockingConstraintController constraints;
    private BlockPos otherPortPos;
    private BlockPos magnetTargetPos;
    private CargoDockingEndpointIdentity logicalPeer;
    private boolean temporaryDock;

    CargoDockingPairingService(CargoDockingPortBlockEntity port,
                               CargoDockingConstraintController constraints) {
        this.port = port;
        this.constraints = constraints;
    }

    boolean hasOtherPort() {
        return this.otherPortPos != null && this.constraints.isValid();
    }

    boolean hasLogicalPeer() {
        return this.logicalPeer != null;
    }

    boolean isTemporaryDock() {
        return this.temporaryDock;
    }

    boolean hasTarget() {
        return this.magnetTargetPos != null;
    }

    BlockPos otherPortPos() {
        return this.otherPortPos;
    }

    CargoDockingPortBlockEntity otherPort() {
        if (this.port.getLevel() == null || this.otherPortPos == null) return null;
        BlockEntity blockEntity = this.port.getLevel().getBlockEntity(this.otherPortPos);
        return blockEntity instanceof CargoDockingPortBlockEntity other ? other : null;
    }

    boolean canPairWith(CargoDockingPortBlockEntity other) {
        if (other == this.port || this.port.getLevel() == null || other == null
            || other.getLevel() != this.port.getLevel()) return false;
        if (!this.port.isActiveConnector() || !other.isPassivePort()) return false;
        if (!CargoDockingConnectorGroupManager.canPair(this.port, other)) return false;
        if (this.port.getLevel() instanceof ServerLevel level
            && CargoDockingPortIndex.supportOwner(level, other.getBlockPos()) != null) return false;
        if (!this.port.isMagnetPowered() || this.hasOtherPort() || other.hasOtherPort()) return false;
        return directionsOpposed(this.port, other);
    }

    void setDock(CargoDockingPortBlockEntity other) {
        this.setDock(other, true);
    }

    private void setDock(CargoDockingPortBlockEntity other, boolean allowTemporary) {
        if (!(this.port.getLevel() instanceof ServerLevel level) || other == null
            || other.getLevel() != level || this.hasOtherPort()) return;
        if (!this.port.isActiveConnector() || !other.isPassivePort()
            || other.hasOtherPort() || !CargoDockingConnectorGroupManager.canPair(this.port, other)
            || !directionsOpposed(this.port, other)
            || !tipsWithin(level, this.port, other, RESTORE_DISTANCE)) return;
        CargoDockingGroupKey group = CargoDockingGroupKey.from(this.port);
        CargoDockingGroupKey owner = CargoDockingPortIndex.supportOwner(level, other.getBlockPos());
        if (owner != null && !owner.equals(group)) return;
        CargoDockingSupportSnapshot matches = CargoDockingCompleteness.match(level, this.port, other);
        if (matches == null) return;
        boolean complete = CargoDockingCompleteness.isComplete(other, matches);
        if (!complete && (!allowTemporary || CargoDockingCompleteness.hasEnoughConnectors(this.port, other))) return;
        var peer = CargoDockingEndpointIdentity.from(other);
        if (peer == null) return;
        if (!this.constraints.connect(level, other)) return;
        this.logicalPeer = peer;
        this.temporaryDock = !complete;
        this.otherPortPos = other.getBlockPos().immutable();
        other.pairingService().otherPortPos = this.port.getBlockPos().immutable();
        this.setMagnetTarget(null);
        CargoDockingPortIndex.recordPair(level, this.port, other);
        this.port.clearSearchTimer();
        CargoDockingConnectorGroupManager.onPhysicalDock(this.port, other, matches, complete);
        this.port.setChanged();
        other.setChanged();
    }

    boolean restore(ServerLevel level, CargoDockingPortBlockEntity other) {
        if (this.port.getLevel() != level || this.hasOtherPort()) return false;
        this.setDock(other, false);
        return this.hasOtherPort();
    }

    CargoDockingEndpointIdentity restoreIdentity() {
        return this.port.isActiveConnector() && !this.temporaryDock ? this.logicalPeer : null;
    }

    CargoDockingEndpointIdentity suspendForRestore() {
        CargoDockingEndpointIdentity identity = this.logicalPeer;
        if (identity == null) return null;
        this.clearRuntimeState();
        this.logicalPeer = identity;
        return identity;
    }

    boolean canLockWith(CargoDockingPortBlockEntity other) {
        return this.canGuideWith(other, LOCK_DISTANCE);
    }

    boolean canGuideWith(CargoDockingPortBlockEntity other, double maxDistance) {
        return this.canPairWith(other) && this.port.getLevel() instanceof ServerLevel level
            && tipsWithin(level, this.port, other, maxDistance);
    }

    void reset() {
        boolean changed = this.clearLocal();
        if (this.port.getLevel() instanceof ServerLevel level) {
            CargoDockingPortIndex.clearReferencesTo(level, this.port);
        }
        if (changed) this.port.notifyUpdate();
    }

    boolean clearLocal() {
        boolean changed = this.clearRuntimeState();
        if (this.logicalPeer != null) changed = true;
        this.logicalPeer = null;
        this.temporaryDock = false;
        return changed;
    }

    private boolean clearRuntimeState() {
        boolean changed = this.constraints.hasState()
            || this.otherPortPos != null || this.magnetTargetPos != null;
        this.setMagnetTarget(null);
        this.constraints.clear();
        if (this.port.getLevel() instanceof ServerLevel level) {
            CargoDockingPortIndex.clearPair(level, this.port.getBlockPos());
        }
        this.otherPortPos = null;
        return changed;
    }

    void search(ServerLevel level) {
        CargoDockingPortBlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (CargoDockingPortBlockEntity other
            : CargoDockingPortIndex.nearby(level, this.port, MAGNET_PAIR_DISTANCE)) {
            if (!this.canGuideWith(other, MAGNET_PAIR_DISTANCE)
                || CargoDockingPortIndex.hasDockBetween(level, this.port, other)) continue;
            if (tipsWithin(level, this.port, other, LOCK_DISTANCE)) {
                this.setDock(other);
                if (this.hasOtherPort()) return;
            }
            double distance = tipDistance(level, this.port, other);
            if (distance < nearestDistance) {
                nearest = other;
                nearestDistance = distance;
            }
        }
        this.setMagnetTarget(nearest);
    }

    boolean guideCurrentTarget(ServerLevel level) {
        if (this.magnetTargetPos == null) return false;
        BlockEntity blockEntity = level.getBlockEntity(this.magnetTargetPos);
        if (!(blockEntity instanceof CargoDockingPortBlockEntity other)
            || !this.canGuideWith(other, MAGNET_PAIR_DISTANCE)
            || CargoDockingPortIndex.hasDockBetween(level, this.port, other)) {
            this.setMagnetTarget(null);
            return false;
        }
        if (tipsWithin(level, this.port, other, LOCK_DISTANCE)) {
            this.setDock(other);
            if (this.hasOtherPort()) return true;
        }
        CargoDockingPortPair.guideTogether(level, this.port, other);
        return true;
    }

    void smooth(ServerLevel level) {
        if (this.port.isActiveConnector()) this.constraints.smooth(level, this.otherPort());
    }

    boolean isDockStillValid() {
        CargoDockingPortBlockEntity other = this.otherPort();
        return other != null && this.constraints.isValid()
            && (this.constraints.isAligning() || directionsOpposed(this.port, other))
            && (this.port.isMagnetPowered() || other.isMagnetPowered());
    }

    boolean hasPoweredDockPeer() {
        CargoDockingPortBlockEntity other = this.otherPort();
        return other != null && other.isMagnetPowered();
    }

    void clearTarget() {
        this.setMagnetTarget(null);
    }

    private void setMagnetTarget(CargoDockingPortBlockEntity target) {
        BlockPos next = target == null ? null : target.getBlockPos().immutable();
        if (java.util.Objects.equals(this.magnetTargetPos, next)) return;
        this.magnetTargetPos = next;
    }
}
