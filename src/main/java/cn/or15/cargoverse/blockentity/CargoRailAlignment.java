package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.ALIGNMENT_TICKS;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.frameForAxes;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceFrame;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.inverseMainOrientation;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.Projection;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.RailGroup;

/** Short-lived fixed constraint that moves a captured interface onto its rail. */
final class CargoRailAlignment {
    private final Vector3d railAnchorLocal;
    private final Vector3d interfaceLocal;
    private final Vector3d initialRelativePosition;
    private final Quaterniond initialRelativeOrientation;
    private final Quaterniond targetRelativeOrientation;
    private int ticksRemaining = ALIGNMENT_TICKS;

    private CargoRailAlignment(Vector3d railAnchorLocal, Vector3d interfaceLocal,
                               Vector3d initialRelativePosition,
                               Quaterniond initialRelativeOrientation,
                               Quaterniond targetRelativeOrientation) {
        this.railAnchorLocal = railAnchorLocal;
        this.interfaceLocal = interfaceLocal;
        this.initialRelativePosition = initialRelativePosition;
        this.initialRelativeOrientation = initialRelativeOrientation;
        this.targetRelativeOrientation = targetRelativeOrientation;
    }

    static CargoRailAlignment create(RailGroup group, ServerSubLevel cargo,
                                     CargoRailBlockEntity interfaceEntity, Projection projection) {
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        Quaterniond initialOrientation = inverseMainOrientation(group)
            .mul(cargo.logicalPose().orientation());
        Quaterniond railFrame = frameForAxes(projection.axisLocal(), projection.normalLocal());
        Quaterniond cargoFrame = interfaceFrame(facing, projection.interfaceAxisSign());
        Quaterniond targetOrientation = new Quaterniond(railFrame)
            .mul(new Quaterniond(cargoFrame).invert()).normalize();
        Vector3d initialPosition = new Vector3d(projection.closestGlobal())
            .sub(projection.interfaceGlobal());
        new Quaterniond(cargo.logicalPose().orientation()).invert().transform(initialPosition);
        return new CargoRailAlignment(new Vector3d(projection.railAnchorLocal()),
            new Vector3d(projection.interfaceLocal()), initialPosition,
            initialOrientation, targetOrientation);
    }

    PhysicsConstraintHandle step(ServerLevel level, RailGroup group, ServerSubLevel cargo) {
        double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
        double rotationProgress = Math.max(0.0D, Math.min(1.0D, progress * 2.0D));
        Vector3d cargoAnchor = new Vector3d(this.interfaceLocal)
            .fma(1.0D - progress, this.initialRelativePosition);
        Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
            .slerp(this.targetRelativeOrientation, rotationProgress);
        try {
            PhysicsConstraintHandle handle = SubLevelContainer.getContainer(level).physicsSystem().getPipeline()
                .addConstraint(group.main, cargo, new FixedConstraintConfiguration(
                    new Vector3d(this.railAnchorLocal), cargoAnchor, relativeOrientation));
            this.ticksRemaining--;
            return handle;
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("[CargoRail] Failed to create alignment constraint", exception);
            return null;
        }
    }

    boolean isDone() {
        return this.ticksRemaining <= 0;
    }
}
