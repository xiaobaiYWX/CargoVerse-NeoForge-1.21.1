package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Captures a passive point inside the interface part's local alignment range. */
final class RotaryDockingPairingService {
    static final double CAPTURE_RADIUS = 0.60D;

    private final RotaryDockingConnectorBlockEntity connector;
    private final RotaryDockingConstraintController constraints;
    private RotaryDockingEndpointIdentity candidateIdentity;
    private RotaryDockingEndpointIdentity connectedIdentity;
    private HeavyConnectionPointBlockEntity resolvedPoint;
    private boolean recaptureBlockedUntilReleased;

    RotaryDockingPairingService(RotaryDockingConnectorBlockEntity connector,
                                RotaryDockingConstraintController constraints) {
        this.connector = connector;
        this.constraints = constraints;
    }

    void searchAndCapture(ServerLevel level) {
        if (this.recaptureBlockedUntilReleased) return;
        if (this.constraints.hasFinalization()) return;
        HeavyConnectionPointBlockEntity candidate = this.resolveCandidate(level);
        if (candidate != null) {
            if (!this.constraints.align(level, candidate)) this.cancelCandidate(level);
            return;
        }
        candidate = this.findNearest(level);
        if (candidate == null) {
            return;
        }
        RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(candidate);
        if (identity == null || !RotaryDockingPortIndex.reserve(level, identity,
            this.connector.getBlockPos())) {
            return;
        }
        if (!this.constraints.capture(level, candidate)) {
            RotaryDockingPortIndex.release(level, identity,
                this.connector.getBlockPos());
            return;
        }
        this.candidateIdentity = identity;
        this.resolvedPoint = candidate;
        this.connector.onPairingIdentityChanged();
    }

    boolean canCommit(ServerLevel level) {
        HeavyConnectionPointBlockEntity candidate = this.resolveCandidate(level);
        if (candidate != null && this.constraints.isValid()) return true;
        if (candidate == null) return false;
        if (this.constraints.alignmentComplete(level)
            && this.constraints.mayPrepareFinalization(level)) {
            RotaryDockingAlignmentCoordinator.prepareFinalization(level, this.constraints);
        }
        if (!this.constraints.readyForIndependentCommit()) return false;
        if (!this.constraints.finalizationMain()
            && !RotaryDockingGeometry.withinFinalLockTolerance(
                level, this.connector, candidate)) {
            this.recaptureBlockedUntilReleased = true;
            this.constraints.rejectFinal();
            return false;
        }
        this.constraints.installPersistent(level, candidate);
        if (!this.constraints.isValid()) this.constraints.rejectFinal();
        return this.constraints.isValid();
    }

    boolean alignmentComplete(ServerLevel level) {
        return this.candidateIdentity != null && this.constraints.alignmentComplete(level);
    }

    boolean finalLockTimedOut(ServerLevel level) {
        boolean rejected = this.constraints.consumeFinalRejection();
        if (rejected) this.recaptureBlockedUntilReleased = true;
        return rejected;
    }

    boolean abortFailedFinalization(ServerLevel level) {
        if (!this.constraints.hasFinalization()) return false;
        if (!this.constraints.consumeFinalRejection()) return false;
        this.recaptureBlockedUntilReleased = true;
        this.cancelCandidate(level);
        return true;
    }

    void onFullyReleased() {
        this.recaptureBlockedUntilReleased = false;
    }

    boolean recaptureBlockedUntilReleased() {
        return this.recaptureBlockedUntilReleased;
    }

    boolean commit(ServerLevel level) {
        HeavyConnectionPointBlockEntity candidate = this.resolveCandidate(level);
        if (candidate == null || !this.canCommit(level)) return false;
        if (!this.constraints.isValid() && !this.constraints.promote(level, candidate)) return false;
        if (!this.constraints.finalizationCommitted()) {
            this.constraints.clear(level);
            return false;
        }
        this.connectedIdentity = this.candidateIdentity;
        this.candidateIdentity = null;
        this.connector.onPairingIdentityChanged();
        return true;
    }

    RotaryDockingEndpointStatus trackedEndpointStatus(ServerLevel level) {
        RotaryDockingEndpointIdentity identity = this.connectedIdentity != null
            ? this.connectedIdentity : this.candidateIdentity;
        if (identity == null) return RotaryDockingEndpointStatus.NONE;
        if (this.connectedIdentity != null && !this.constraints.isValid()) {
            return RotaryDockingEndpointStatus.INVALID;
        }
        if (this.candidateIdentity != null && !this.constraints.hasTemporary(level)
            && !this.constraints.hasFinalization() && !this.constraints.isValid()) {
            return RotaryDockingEndpointStatus.INVALID;
        }
        RotaryDockingEndpointIdentity.Resolution resolved = this.resolveTracked(level, identity);
        if (resolved.status() == RotaryDockingEndpointIdentity.Status.WAITING) {
            return RotaryDockingEndpointStatus.WAITING;
        }
        if (resolved.status() == RotaryDockingEndpointIdentity.Status.INVALID) {
            return RotaryDockingEndpointStatus.INVALID;
        }
        if (this.connectedIdentity != null) return RotaryDockingEndpointStatus.VALID;
        // Shared guidance may move a slow member outside the original capture
        // radius. Finalization owns that candidate until its own actuator closes;
        // at full travel the normal geometry/final-tolerance checks apply again.
        if (this.connector.engagementProgress() < 1.0D
            && (this.constraints.hasTemporary(level)
                || this.constraints.hasFinalization())) {
            return RotaryDockingEndpointStatus.VALID;
        }
        return this.geometryCompatible(level, resolved.point())
            ? RotaryDockingEndpointStatus.VALID : RotaryDockingEndpointStatus.INVALID;
    }

    void disconnect(ServerLevel level) {
        if (this.connectedIdentity != null) {
            RotaryDockingPortIndex.release(level, this.connectedIdentity, this.connector.getBlockPos());
        }
        if (this.candidateIdentity != null) {
            RotaryDockingPortIndex.release(level, this.candidateIdentity, this.connector.getBlockPos());
        }
        this.constraints.clear(level);
        this.connectedIdentity = null;
        this.candidateIdentity = null;
        this.resolvedPoint = null;
        this.connector.onPairingIdentityChanged();
    }

    void cancelCandidate(ServerLevel level) {
        if (this.candidateIdentity != null) {
            RotaryDockingPortIndex.release(level, this.candidateIdentity, this.connector.getBlockPos());
        }
        if (this.candidateIdentity != null && this.constraints.isValid()) {
            this.constraints.clear(level);
        } else {
            this.constraints.clearTemporary(level);
            this.constraints.clearFinalization();
        }
        this.candidateIdentity = null;
        this.resolvedPoint = null;
        this.connector.onPairingIdentityChanged();
    }

    boolean hasCandidate() {
        return this.candidateIdentity != null
            && this.connector.getLevel() instanceof ServerLevel serverLevel
            && (this.constraints.hasTemporary(serverLevel)
                || this.constraints.hasFinalization()
                || this.constraints.isValid());
    }

    boolean isConnected() {
        return this.constraints.isValid() && this.connectedIdentity != null;
    }

    boolean isConnectedTo(RotaryDockingEndpointIdentity passive) {
        return passive != null && (passive.equals(this.connectedIdentity)
            || passive.equals(this.candidateIdentity));
    }

    RotaryDockingRestoreRecord restoreRecord() {
        if (this.connectedIdentity != null) {
            return new RotaryDockingRestoreRecord(this.connectedIdentity,
                RotaryDockingRestoreRecord.Phase.CONNECTED);
        }
        return this.candidateIdentity == null ? null
            : new RotaryDockingRestoreRecord(this.candidateIdentity,
                RotaryDockingRestoreRecord.Phase.CANDIDATE);
    }

    RotaryDockingRestoreRecord suspendForRestore(ServerLevel level) {
        RotaryDockingRestoreRecord record = this.restoreRecord();
        if (record == null) return null;
        if (this.connectedIdentity != null) {
            RotaryDockingPortIndex.release(level, this.connectedIdentity, this.connector.getBlockPos());
        }
        if (this.candidateIdentity != null) {
            RotaryDockingPortIndex.release(level, this.candidateIdentity, this.connector.getBlockPos());
        }
        this.constraints.clear(level);
        this.connectedIdentity = null;
        this.candidateIdentity = null;
        this.resolvedPoint = null;
        return record;
    }

    boolean restoreCandidate(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (!this.geometryCompatible(level, passive)) return false;
        RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(passive);
        if (identity == null || !RotaryDockingPortIndex.reserve(
            level, identity, this.connector.getBlockPos())) return false;
        if (!this.constraints.capture(level, passive)) {
            RotaryDockingPortIndex.release(level, identity, this.connector.getBlockPos());
            return false;
        }
        this.candidateIdentity = identity;
        this.resolvedPoint = passive;
        return true;
    }

    boolean restoreConnected(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (!this.geometryCompatible(level, passive)) return false;
        RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(passive);
        if (identity == null || !RotaryDockingPortIndex.reserve(
            level, identity, this.connector.getBlockPos())) return false;
        if (!this.constraints.restoreRotary(level, passive)) {
            RotaryDockingPortIndex.release(level, identity, this.connector.getBlockPos());
            return false;
        }
        this.connectedIdentity = identity;
        this.resolvedPoint = passive;
        return true;
    }

    private HeavyConnectionPointBlockEntity findNearest(ServerLevel level) {
        HeavyConnectionPointBlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (HeavyConnectionPointBlockEntity passive
            : RotaryDockingPortIndex.nearby(level, this.connector, CAPTURE_RADIUS)) {
            if (!this.isAvailable(level, passive)) continue;
            double distance = RotaryDockingGeometry.captureDistance(level, this.connector, passive);
            if (distance < nearestDistance) {
                nearest = passive;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private HeavyConnectionPointBlockEntity resolveCandidate(ServerLevel level) {
        if (this.candidateIdentity == null) return null;
        RotaryDockingEndpointIdentity.Resolution resolved =
            this.resolveTracked(level, this.candidateIdentity);
        return resolved.status() == RotaryDockingEndpointIdentity.Status.FOUND
            && (this.constraints.isValid()
                || this.constraints.hasFinalization()
                || this.isCapturedCompatible(level, resolved.point())) ? resolved.point() : null;
    }

    private boolean isAvailable(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        RotaryDockingEndpointIdentity identity = passive == null
            ? null : RotaryDockingEndpointIdentity.from(passive);
        return identity != null
            && !RotaryDockingPortIndex.isReserved(level, identity)
            && this.geometryCompatible(level, passive);
    }

    private boolean isCapturedCompatible(ServerLevel level,
                                         HeavyConnectionPointBlockEntity passive) {
        return passive != null && this.constraints.hasTemporary(level)
            && RotaryDockingGeometry.differentBodies(this.connector, passive);
    }

    private boolean geometryCompatible(ServerLevel level,
                                       HeavyConnectionPointBlockEntity passive) {
        return passive != null
            && RotaryDockingGeometry.differentBodies(this.connector, passive)
            && RotaryDockingGeometry.bearingAxesWithinCaptureAngle(
                level, this.connector, passive)
            && RotaryDockingGeometry.captureDistance(level, this.connector, passive) <= CAPTURE_RADIUS;
    }

    private RotaryDockingEndpointIdentity.Resolution resolveTracked(
        ServerLevel level, RotaryDockingEndpointIdentity identity) {
        if (this.resolvedPoint != null && !this.resolvedPoint.isRemoved()
            && this.resolvedPoint.getLevel() == level) {
            return new RotaryDockingEndpointIdentity.Resolution(
                RotaryDockingEndpointIdentity.Status.FOUND, this.resolvedPoint);
        }
        RotaryDockingEndpointIdentity.Resolution resolution = identity.resolve(level);
        this.resolvedPoint = resolution.status() == RotaryDockingEndpointIdentity.Status.FOUND
            ? resolution.point() : null;
        return resolution;
    }
}
