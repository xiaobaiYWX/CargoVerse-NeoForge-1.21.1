package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Captures a passive point inside the interface part's local alignment range. */
final class RotaryDockingPairingService {
    static final double CAPTURE_RADIUS = 0.60D;

    private final RotaryDockingConnectorBlockEntity connector;
    private final RotaryDockingConstraintController constraints;
    private RotaryDockingEndpointIdentity candidateIdentity;
    private RotaryDockingEndpointIdentity connectedIdentity;

    RotaryDockingPairingService(RotaryDockingConnectorBlockEntity connector,
                                RotaryDockingConstraintController constraints) {
        this.connector = connector;
        this.constraints = constraints;
    }

    void searchAndCapture(ServerLevel level) {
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
        this.connector.onPairingIdentityChanged();
    }

    boolean canCommit(ServerLevel level) {
        HeavyConnectionPointBlockEntity candidate = this.resolveCandidate(level);
        return candidate != null && this.isCapturedCompatible(level, candidate)
            && this.constraints.alignmentComplete();
    }

    boolean commit(ServerLevel level) {
        HeavyConnectionPointBlockEntity candidate = this.resolveCandidate(level);
        if (candidate == null || !this.canCommit(level)) return false;
        if (!this.constraints.promote(level, candidate)) return false;
        this.connectedIdentity = this.candidateIdentity;
        this.candidateIdentity = null;
        this.connector.onPairingIdentityChanged();
        return true;
    }

    boolean connectionValid(ServerLevel level) {
        if (!this.constraints.isValid() || this.connectedIdentity == null) return false;
        RotaryDockingEndpointIdentity.Resolution resolved = this.connectedIdentity.resolve(level);
        return resolved.status() == RotaryDockingEndpointIdentity.Status.FOUND
            && RotaryDockingGeometry.differentBodies(this.connector, resolved.point());
    }

    void disconnect(ServerLevel level) {
        if (this.connectedIdentity != null) {
            RotaryDockingPortIndex.release(level, this.connectedIdentity, this.connector.getBlockPos());
        }
        if (this.candidateIdentity != null) {
            RotaryDockingPortIndex.release(level, this.candidateIdentity, this.connector.getBlockPos());
        }
        this.constraints.clear();
        this.connectedIdentity = null;
        this.candidateIdentity = null;
        this.connector.onPairingIdentityChanged();
    }

    void cancelCandidate(ServerLevel level) {
        if (this.candidateIdentity != null) {
            RotaryDockingPortIndex.release(level, this.candidateIdentity, this.connector.getBlockPos());
        }
        this.constraints.clearTemporary();
        this.candidateIdentity = null;
        this.connector.onPairingIdentityChanged();
    }

    boolean hasCandidate() {
        return this.candidateIdentity != null && this.constraints.hasTemporary();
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
        this.constraints.clear();
        this.connectedIdentity = null;
        this.candidateIdentity = null;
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
        RotaryDockingEndpointIdentity.Resolution resolved = this.candidateIdentity.resolve(level);
        if (resolved.status() != RotaryDockingEndpointIdentity.Status.FOUND
            || !this.isCapturedCompatible(level, resolved.point())) {
            this.cancelCandidate(level);
            return null;
        }
        return resolved.point();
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
        return passive != null && this.constraints.hasTemporary()
            && this.geometryCompatible(level, passive);
    }

    private boolean geometryCompatible(ServerLevel level,
                                       HeavyConnectionPointBlockEntity passive) {
        return passive != null
            && RotaryDockingGeometry.differentBodies(this.connector, passive)
            && RotaryDockingGeometry.bearingAxesWithinCaptureAngle(
                level, this.connector, passive)
            && RotaryDockingGeometry.captureDistance(level, this.connector, passive) <= CAPTURE_RADIUS;
    }
}
