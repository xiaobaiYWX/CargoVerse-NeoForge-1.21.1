package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;

/** Owns the shared fixed constraint and its short smoothing lifecycle. */
final class CargoDockingConstraintController {
    private final CargoDockingPortBlockEntity port;
    private FixedConstraintHandle handle;
    private CargoDockingConstraintSmoother smoother;

    CargoDockingConstraintController(CargoDockingPortBlockEntity port) {
        this.port = port;
    }

    boolean connect(ServerLevel level, CargoDockingPortBlockEntity other) {
        FixedConstraintHandle created = CargoDockingConstraintFactory.create(level, this.port, other);
        if (created == null) return false;
        this.install(created, CargoDockingConstraintSmoother.create(level, this.port, other));
        other.constraintController().install(created, null);
        register(level, created, this.port, other);
        return true;
    }

    boolean isValid() {
        return this.handle != null && this.handle.isValid();
    }

    boolean hasState() {
        return this.handle != null || this.smoother != null;
    }

    FixedConstraintHandle currentHandle() {
        return this.handle;
    }

    boolean isAligning() {
        return this.smoother != null;
    }

    void breakConstraint() {
        if (this.handle != null && this.handle.isValid()) this.handle.remove();
    }

    void smooth(ServerLevel level, CargoDockingPortBlockEntity other) {
        if (this.smoother == null || other == null) return;
        FixedConstraintHandle next = this.smoother.step(level, this.port, other);
        if (next == null) {
            this.smoother = null;
            other.setPortVisualState(CargoDockingPortVisualState.NORMAL);
            return;
        }
        FixedConstraintHandle previous = this.handle;
        if (previous != null) CargoFixedConstraintIndex.unregister(level, previous);
        if (previous != null && previous.isValid()) previous.remove();
        this.handle = next;
        other.constraintController().replaceSharedHandle(next);
        register(level, next, this.port, other);
        if (this.smoother.isDone()) {
            this.smoother = null;
            other.setPortVisualState(CargoDockingPortVisualState.NORMAL);
            this.port.setChanged();
            other.setChanged();
        }
    }

    void clear() {
        FixedConstraintHandle previous = this.handle;
        if (previous != null && this.port.getLevel() instanceof ServerLevel level) {
            CargoFixedConstraintIndex.unregister(level, previous);
        }
        if (previous != null && previous.isValid()) previous.remove();
        this.handle = null;
        this.smoother = null;
    }

    private void install(FixedConstraintHandle handle, CargoDockingConstraintSmoother smoother) {
        this.handle = handle;
        this.smoother = smoother;
    }

    private void replaceSharedHandle(FixedConstraintHandle handle) {
        this.handle = handle;
        this.smoother = null;
    }

    private static void register(ServerLevel level, FixedConstraintHandle handle,
                                 CargoDockingPortBlockEntity firstPort,
                                 CargoDockingPortBlockEntity secondPort) {
        if (firstPort.getLatestSubLevel() instanceof ServerSubLevel first
            && secondPort.getLatestSubLevel() instanceof ServerSubLevel second) {
            CargoFixedConstraintIndex.register(level, handle, first, second);
        }
    }
}
