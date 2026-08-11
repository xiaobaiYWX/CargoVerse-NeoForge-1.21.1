package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import net.minecraft.server.level.ServerLevel;

/** Owns temporary alignment and live rotary handles; Sable handles are never serialized. */
final class RotaryDockingConstraintController {
    private final RotaryDockingConnectorBlockEntity connector;
    private FixedConstraintHandle temporaryHandle;
    private RotaryDockingAlignment alignment;
    private RotaryConstraintHandle persistentHandle;

    RotaryDockingConstraintController(RotaryDockingConnectorBlockEntity connector) {
        this.connector = connector;
    }

    boolean capture(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.hasTemporary() || this.isValid()) return false;
        RotaryDockingAlignment created = RotaryDockingAlignment.create(level, this.connector, passive);
        if (created == null) return false;
        FixedConstraintHandle firstStep = created.step(level, this.connector, passive);
        if (firstStep == null) return false;
        this.alignment = created;
        this.temporaryHandle = firstStep;
        return true;
    }

    boolean align(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (!this.hasTemporary() || this.alignment == null) return false;
        if (this.alignment.isDone()) return true;
        FixedConstraintHandle next = this.alignment.step(level, this.connector, passive);
        if (next == null) return false;
        FixedConstraintHandle previous = this.temporaryHandle;
        this.temporaryHandle = next;
        if (previous != null && previous.isValid()) previous.remove();
        return true;
    }

    boolean alignmentComplete() {
        return this.hasTemporary() && this.alignment != null && this.alignment.isDone();
    }

    boolean promote(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (!this.alignmentComplete() || this.isValid()) return false;
        RotaryConstraintHandle created = RotaryDockingConstraintFactory.create(level, this.connector, passive);
        if (created == null) return false;
        this.persistentHandle = created;
        this.clearTemporary();
        return true;
    }

    boolean restoreRotary(ServerLevel level, HeavyConnectionPointBlockEntity passive) {
        if (this.hasTemporary() || this.isValid()) return false;
        RotaryConstraintHandle created = RotaryDockingConstraintFactory.create(
            level, this.connector, passive);
        if (created == null) return false;
        this.persistentHandle = created;
        return true;
    }

    boolean isValid() {
        return this.persistentHandle != null && this.persistentHandle.isValid();
    }

    boolean hasTemporary() {
        return this.temporaryHandle != null && this.temporaryHandle.isValid();
    }

    void clearTemporary() {
        if (this.temporaryHandle != null && this.temporaryHandle.isValid()) {
            this.temporaryHandle.remove();
        }
        this.temporaryHandle = null;
        this.alignment = null;
    }

    void clear() {
        this.clearTemporary();
        if (this.persistentHandle != null && this.persistentHandle.isValid()) {
            this.persistentHandle.remove();
        }
        this.persistentHandle = null;
    }
}
