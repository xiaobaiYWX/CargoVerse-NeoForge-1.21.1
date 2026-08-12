package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import net.minecraft.server.level.ServerLevel;

/** Owns temporary alignment and live rotary handles; Sable handles are never serialized. */
final class RotaryDockingConstraintController {
    private final RotaryDockingConnectorBlockEntity connector;
    private RotaryDockingAlignmentCoordinator.StructurePair alignmentKey;
    private RotaryConstraintHandle persistentHandle;
    private boolean finalRejected;
    private RotaryDockingAlignmentCoordinator.FinalizationGroup finalizationGroup;
    private boolean finalizationMain;

    RotaryDockingConstraintController(RotaryDockingConnectorBlockEntity connector) {
        this.connector = connector;
    }

    boolean capture(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.hasTemporary(level) || this.isValid()) return false;
        return RotaryDockingAlignmentCoordinator.capture(
            level, this, this.connector, passive);
    }

    boolean align(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        return RotaryDockingAlignmentCoordinator.align(level, this);
    }

    boolean alignmentComplete(ServerLevel level) {
        return RotaryDockingAlignmentCoordinator.alignmentComplete(level, this);
    }

    boolean promote(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.isValid()) return true;
        if (!this.alignmentComplete(level)) return false;
        RotaryConstraintHandle created = RotaryDockingConstraintFactory.create(level, this.connector, passive);
        if (created == null) return false;
        this.persistentHandle = created;
        this.clearTemporary(level);
        return true;
    }

    void installPersistent(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.isValid()) return;
        RotaryConstraintHandle created = RotaryDockingConstraintFactory.createAtCurrentPosition(
            level, this.connector, passive);
        if (created != null) this.persistentHandle = created;
    }

    void rejectFinal() {
        if (this.finalizationMain && this.finalizationGroup != null) {
            this.finalizationGroup.rejectAll();
        } else {
            this.markFinalRejected();
        }
    }

    void markFinalRejected() {
        this.finalRejected = true;
    }

    boolean consumeFinalRejection() {
        boolean rejected = this.finalRejected;
        this.finalRejected = false;
        return rejected;
    }

    void attachFinalization(RotaryDockingAlignmentCoordinator.FinalizationGroup group,
                            boolean main) {
        this.finalizationGroup = group;
        this.finalizationMain = main;
    }

    boolean readyForIndependentCommit() {
        if (this.finalizationGroup == null) return false;
        RotaryDockingAlignmentCoordinator.FinalizationGroup.State state =
            this.finalizationGroup.state();
        return state != RotaryDockingAlignmentCoordinator.FinalizationGroup.State.MAIN_FAILED
            && (this.finalizationMain
                || state == RotaryDockingAlignmentCoordinator.FinalizationGroup.State.MAIN_LOCKED);
    }

    boolean hasFinalization() {
        return this.finalizationGroup != null;
    }

    boolean mayPrepareFinalization(ServerLevel level) {
        return RotaryDockingAlignmentCoordinator.mayPrepareFinalization(level, this);
    }

    boolean finalizationMain() {
        return this.finalizationMain;
    }

    boolean finalizationCommitted() {
        if (this.finalizationGroup == null) return false;
        if (!this.finalizationGroup.committed(this)) return false;
        // Successful members retain the group reference only when they are the main;
        // the main must keep it so a later disconnect can fail pending subordinates.
        if (!this.finalizationMain) this.detachFinalization();
        return true;
    }

    void clearFinalization() {
        if (this.finalizationGroup != null) this.finalizationGroup.aborted(this);
        this.detachFinalization();
    }

    private void detachFinalization() {
        this.finalizationGroup = null;
        this.finalizationMain = false;
    }

    boolean restoreRotary(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.hasTemporary(level) || this.isValid()) return false;
        RotaryConstraintHandle created = RotaryDockingConstraintFactory.create(
            level, this.connector, passive);
        if (created == null) return false;
        this.persistentHandle = created;
        return true;
    }

    boolean isValid() {
        return this.persistentHandle != null && this.persistentHandle.isValid();
    }

    boolean hasTemporary(ServerLevel level) {
        return RotaryDockingAlignmentCoordinator.hasTemporary(level, this);
    }

    void clearTemporary(ServerLevel level) {
        RotaryDockingAlignmentCoordinator.release(level, this);
    }

    void clear(ServerLevel level) {
        this.clearTemporary(level);
        this.clearFinalization();
        if (this.persistentHandle != null && this.persistentHandle.isValid()) {
            this.persistentHandle.remove();
        }
        this.persistentHandle = null;
    }

    void attachAlignment(RotaryDockingAlignmentCoordinator.StructurePair key) {
        this.alignmentKey = key;
    }

    RotaryDockingAlignmentCoordinator.StructurePair alignmentKey() {
        return this.alignmentKey;
    }

    RotaryDockingConnectorBlockEntity connector() {
        return this.connector;
    }

    void detachAlignment() {
        this.alignmentKey = null;
    }
}
