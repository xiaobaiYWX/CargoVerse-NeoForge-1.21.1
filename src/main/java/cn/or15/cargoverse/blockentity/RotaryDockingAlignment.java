package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Smooth temporary fixed lock that aligns a captured point before bearing promotion. */
final class RotaryDockingAlignment {
    private static final int ALIGNMENT_TICKS = 12;
    private final Vector3d initialRelativePosition;
    private final Quaterniond initialRelativeOrientation;
    private final Quaterniond targetRelativeOrientation;
    private int ticksRemaining = ALIGNMENT_TICKS;

    private RotaryDockingAlignment(Vector3d initialRelativePosition,
                                   Quaterniond initialRelativeOrientation,
                                   Quaterniond targetRelativeOrientation) {
        this.initialRelativePosition = initialRelativePosition;
        this.initialRelativeOrientation = initialRelativeOrientation;
        this.targetRelativeOrientation = targetRelativeOrientation;
    }

    static RotaryDockingAlignment create(ServerLevel level, DockingEndpoint first,
                                          DockingEndpoint second) {
        ServerSubLevel firstBody = first.dockingSubLevel() instanceof ServerSubLevel body ? body : null;
        if (!(second.dockingSubLevel() instanceof ServerSubLevel secondBody)
            || !RotaryDockingGeometry.differentBodies(first, second)) return null;
        Vec3 firstAnchor = Sable.HELPER.projectOutOfSubLevel(level, first.dockingSurfacePosition());
        Vec3 secondAnchor = Sable.HELPER.projectOutOfSubLevel(level, second.dockingSurfacePosition());
        Quaterniond firstOrientation = firstBody == null
            ? new Quaterniond() : new Quaterniond(firstBody.logicalPose().orientation());
        Quaterniond secondOrientation = new Quaterniond(secondBody.logicalPose().orientation());
        Vector3d initialPosition = RotaryDockingGeometry.vector(firstAnchor.subtract(secondAnchor));
        new Quaterniond(secondOrientation).invert().transform(initialPosition);
        Quaterniond initialRelative = new Quaterniond(firstOrientation).invert().mul(secondOrientation);
        Vector3d firstAxis = RotaryDockingGeometry.globalDirection(level, first, first.bearingAxis());
        Vector3d secondAxis = RotaryDockingGeometry.globalDirection(level, second, second.bearingAxis());
        if (firstAxis.dot(secondAxis) < 0.0D) secondAxis.negate();
        Quaterniond axisCorrection = new Quaterniond().rotationTo(secondAxis, firstAxis);
        Quaterniond targetSecond = axisCorrection.mul(secondOrientation);
        Quaterniond targetRelative = new Quaterniond(firstOrientation).invert()
            .mul(targetSecond).normalize();
        return new RotaryDockingAlignment(initialPosition, initialRelative, targetRelative);
    }

    FixedConstraintHandle step(ServerLevel level, DockingEndpoint first, DockingEndpoint second) {
        ServerSubLevel firstBody = first.dockingSubLevel() instanceof ServerSubLevel body ? body : null;
        if (!(second.dockingSubLevel() instanceof ServerSubLevel secondBody)) return null;
        double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
        Vector3d secondAnchor = RotaryDockingGeometry.vector(second.dockingSurfacePosition())
            .fma(1.0D - progress, this.initialRelativePosition);
        Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
            .slerp(this.targetRelativeOrientation, progress);
        FixedConstraintHandle handle = SubLevelContainer.getContainer(level).physicsSystem().getPipeline()
            .addConstraint(firstBody, secondBody, new FixedConstraintConfiguration(
                RotaryDockingGeometry.vector(first.dockingSurfacePosition()), secondAnchor,
                relativeOrientation));
        this.ticksRemaining--;
        return handle;
    }

    boolean isDone() {
        return this.ticksRemaining <= 0;
    }

}
