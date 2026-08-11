package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;

final class RotaryDockingConstraintFactory {
    private RotaryDockingConstraintFactory() {
    }

    static RotaryConstraintHandle create(ServerLevel level, DockingEndpoint first,
                                         DockingEndpoint second) {
        ServerSubLevel firstBody = first.dockingSubLevel() instanceof ServerSubLevel body ? body : null;
        if (!(second.dockingSubLevel() instanceof ServerSubLevel secondBody)
            || !RotaryDockingGeometry.differentBodies(first, second)) return null;
        return SubLevelContainer.getContainer(level).physicsSystem().getPipeline().addConstraint(
            firstBody, secondBody, new RotaryConstraintConfiguration(
                RotaryDockingGeometry.vector(first.dockingSurfacePosition()),
                RotaryDockingGeometry.vector(second.dockingSurfacePosition()),
                RotaryDockingGeometry.localAxis(first),
                RotaryDockingGeometry.localAxis(second)));
    }
}
