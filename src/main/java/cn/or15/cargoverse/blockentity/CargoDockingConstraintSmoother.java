package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.sameSubLevel;
import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.targetRelativeOrientation;
import static cn.or15.cargoverse.blockentity.CargoDockingGeometry.vector;

/** Gradually replaces the initial dock constraint with an aligned one. */
final class CargoDockingConstraintSmoother {
    private static final int ALIGNMENT_TICKS = 12;
    private final Vector3d initialRelativePosition;
    private final Quaterniond initialRelativeOrientation;
    private final Quaterniond targetRelativeOrientation;
    private int ticksRemaining = ALIGNMENT_TICKS;

    private CargoDockingConstraintSmoother(Vector3d initialRelativePosition,
                                           Quaterniond initialRelativeOrientation,
                                           Quaterniond targetRelativeOrientation) {
        this.initialRelativePosition = initialRelativePosition;
        this.initialRelativeOrientation = initialRelativeOrientation;
        this.targetRelativeOrientation = targetRelativeOrientation;
    }

    static CargoDockingConstraintSmoother create(ServerLevel level,
                                                 CargoDockingPortBlockEntity first,
                                                 CargoDockingPortBlockEntity second) {
        SubLevel firstLevel = first.getLatestSubLevel();
        SubLevel secondLevel = second.getLatestSubLevel();
        if (!(firstLevel instanceof ServerSubLevel firstBody)
            || !(secondLevel instanceof ServerSubLevel secondBody)
            || sameSubLevel(firstBody, secondBody)) return null;
        Vec3 firstTip = Sable.HELPER.projectOutOfSubLevel(level, first.getDockingSurfacePosition());
        Vec3 secondTip = Sable.HELPER.projectOutOfSubLevel(level, second.getDockingSurfacePosition());
        Vector3d initialPosition = new Vector3d(
            firstTip.x - secondTip.x, firstTip.y - secondTip.y, firstTip.z - secondTip.z);
        Quaterniond initialOrientation = new Quaterniond(firstBody.logicalPose().orientation()).invert()
            .mul(secondBody.logicalPose().orientation());
        return new CargoDockingConstraintSmoother(initialPosition, initialOrientation,
            targetRelativeOrientation(level, first, second, firstBody, secondBody));
    }

    FixedConstraintHandle step(ServerLevel level, CargoDockingPortBlockEntity first,
                               CargoDockingPortBlockEntity second) {
        SubLevel firstLevel = first.getLatestSubLevel();
        SubLevel secondLevel = second.getLatestSubLevel();
        if (!(firstLevel instanceof ServerSubLevel firstBody)
            || !(secondLevel instanceof ServerSubLevel secondBody)
            || sameSubLevel(firstBody, secondBody)) return null;
        double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
        double rotationProgress = Math.max(0.0D, Math.min(1.0D, progress * 2.0D));
        Vector3d secondAnchor = vector(second.getDockingSurfacePosition())
            .fma(1.0D - progress, this.initialRelativePosition);
        Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
            .slerp(this.targetRelativeOrientation, rotationProgress);
        FixedConstraintHandle handle = SubLevelContainer.getContainer(level).physicsSystem().getPipeline()
            .addConstraint(firstBody, secondBody, new FixedConstraintConfiguration(
                vector(first.getDockingSurfacePosition()), secondAnchor, relativeOrientation));
        this.ticksRemaining--;
        return handle;
    }

    boolean isDone() { return this.ticksRemaining <= 0; }
}
