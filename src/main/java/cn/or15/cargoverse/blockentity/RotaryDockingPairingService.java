package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Captures a passive point inside the interface part's local alignment range. */
final class RotaryDockingPairingService {
    static final double CAPTURE_RADIUS = 0.60D;

    private final RotaryDockingConnectorBlockEntity connector;
    private final RotaryDockingConstraintController constraints;
    private BlockPos candidatePos;
    private BlockPos connectedPos;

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
        if (!RotaryDockingPortIndex.reserve(level, candidate.getBlockPos(),
            this.connector.getBlockPos())) {
            return;
        }
        if (!this.constraints.capture(level, candidate)) {
            RotaryDockingPortIndex.release(level, candidate.getBlockPos(),
                this.connector.getBlockPos());
            return;
        }
        this.candidatePos = candidate.getBlockPos().immutable();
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
        this.connectedPos = candidate.getBlockPos().immutable();
        this.candidatePos = null;
        return true;
    }

    boolean connectionValid(ServerLevel level) {
        if (!this.constraints.isValid() || this.connectedPos == null) return false;
        return level.getBlockEntity(this.connectedPos) instanceof HeavyConnectionPointBlockEntity passive
            && RotaryDockingGeometry.differentBodies(this.connector, passive);
    }

    void disconnect(ServerLevel level) {
        if (this.connectedPos != null) {
            RotaryDockingPortIndex.release(level, this.connectedPos, this.connector.getBlockPos());
        }
        if (this.candidatePos != null) {
            RotaryDockingPortIndex.release(level, this.candidatePos, this.connector.getBlockPos());
        }
        this.constraints.clear();
        this.connectedPos = null;
        this.candidatePos = null;
    }

    void cancelCandidate(ServerLevel level) {
        if (this.candidatePos != null) {
            RotaryDockingPortIndex.release(level, this.candidatePos, this.connector.getBlockPos());
        }
        this.constraints.clearTemporary();
        this.candidatePos = null;
    }

    boolean hasCandidate() {
        return this.candidatePos != null && this.constraints.hasTemporary();
    }

    boolean isConnected() {
        return this.constraints.isValid() && this.connectedPos != null;
    }

    boolean isConnectedTo(BlockPos passive) {
        return passive != null && (passive.equals(this.connectedPos)
            || passive.equals(this.candidatePos));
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
        if (this.candidatePos == null) return null;
        if (!(level.getBlockEntity(this.candidatePos) instanceof HeavyConnectionPointBlockEntity passive)
            || !this.isCapturedCompatible(level, passive)) {
            this.cancelCandidate(level);
            return null;
        }
        return passive;
    }

    private boolean isAvailable(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        return passive != null
            && !RotaryDockingPortIndex.isReserved(level, passive.getBlockPos())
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
