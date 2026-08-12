package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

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

    static RotaryConstraintHandle createAtCurrentPosition(ServerLevel level, DockingEndpoint first,
                                                          DockingEndpoint second) {
        ServerSubLevel firstBody = first.dockingSubLevel() instanceof ServerSubLevel body ? body : null;
        if (!(second.dockingSubLevel() instanceof ServerSubLevel secondBody)
            || !RotaryDockingGeometry.differentBodies(first, second)) return null;
        Vector3d firstAnchor = RotaryDockingGeometry.vector(first.dockingSurfacePosition());
        Vector3d globalAnchor = RotaryDockingGeometry.vector(
            dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(
                level, first.dockingSurfacePosition()));
        Vector3d secondAnchor = secondBody.logicalPose()
            .transformPositionInverse(globalAnchor, new Vector3d());
        return SubLevelContainer.getContainer(level).physicsSystem().getPipeline().addConstraint(
            firstBody, secondBody, new RotaryConstraintConfiguration(
                firstAnchor, secondAnchor,
                RotaryDockingGeometry.localAxis(first),
                RotaryDockingGeometry.localAxis(second)));
    }
}
