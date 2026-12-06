package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniond;

import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.sameSubLevel;
import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.vector;

/** Creates the physical fixed constraint for a validated port pair. */
final class CargoDockingConstraintFactory {
    private CargoDockingConstraintFactory() {}

    static FixedConstraintHandle create(ServerLevel level, CargoDockingPortBlockEntity first,
                                        CargoDockingPortBlockEntity second) {
        SubLevel firstLevel = first.getLatestSubLevel();
        SubLevel secondLevel = second.getLatestSubLevel();
        if (!(firstLevel instanceof ServerSubLevel firstBody)
            || !(secondLevel instanceof ServerSubLevel secondBody)
            || sameSubLevel(firstBody, secondBody)) return null;
        Quaterniond relativeOrientation = new Quaterniond(firstBody.logicalPose().orientation()).invert()
            .mul(secondBody.logicalPose().orientation());
        return SubLevelContainer.getContainer(level).physicsSystem().getPipeline().addConstraint(
            firstBody, secondBody, new FixedConstraintConfiguration(
                vector(first.getDockingSurfacePosition()), vector(second.getDockingSurfacePosition()),
                relativeOrientation));
    }
}
