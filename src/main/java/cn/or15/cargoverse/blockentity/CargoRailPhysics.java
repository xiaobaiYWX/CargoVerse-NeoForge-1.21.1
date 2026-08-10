package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.mixin.sable.MassTrackerAccessor;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.*;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

/** Stateless rail projection, coordinate-frame, and physics-constraint operations. */
final class CargoRailPhysics {
    private CargoRailPhysics() {}

    static Projection projectionAtSample(ServerLevel level, RailGroup group,
                                                 CargoRailBlockEntity interfaceEntity,
                                                 CargoRailPathGeometry.Hit sample, double interfaceAxisSign) {
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        Vector3d closestGlobal = projectGlobal(level, sample.point);
        Vector3d globalAxis = projectGlobal(level, new Vector3d(sample.point).add(sample.tangent))
            .sub(closestGlobal).normalize();
        return new Projection(sample.distanceAlong, 0.0D, projectGlobal(level, group.originLocal),
            globalAxis, interfaceLocal, new Vector3d(closestGlobal), new Vector3d(closestGlobal),
            new Vector3d(sample.point), new Vector3d(sample.tangent), new Vector3d(sample.normal),
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign);
    }

    static GenericConstraintHandle createSlidingConstraint(ServerLevel level,
                                                                   RailGroup group,
                                                                   ServerSubLevel cargo,
                                                                   Projection projection) {
        Vector3d railAnchor = new Vector3d(projection.railAnchorLocal());
        Vector3d interfaceAnchor = new Vector3d(projection.interfaceLocal());
        Quaterniond railFrame = frameForAxes(projection.axisLocal(), projection.normalLocal());
        Quaterniond cargoFrame = interfaceFrame(projection.interfaceFacing(), projection.interfaceAxisSign());
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        try {
            return pipeline.addConstraint(
                group.main,
                cargo,
                new GenericConstraintConfiguration(
                    railAnchor,
                    interfaceAnchor,
                    railFrame,
                    cargoFrame,
                    EnumSet.copyOf(SLIDING_LOCKS)
                )
            );
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("[CargoRail] Failed to create Generic rail constraint", exception);
            return null;
        }
    }

    static FixedConstraintHandle createFixedConstraint(ServerLevel level,
                                                               RailGroup group,
                                                               ServerSubLevel cargo,
                                                               Projection projection) {
        Vector3d mainAnchor = group.main == null
            ? new Vector3d(projection.interfaceGlobal())
            : group.main.logicalPose().transformPositionInverse(projection.interfaceGlobal(), new Vector3d());
        Vector3d cargoAnchor = new Vector3d(projection.interfaceLocal());
        Quaterniond relativeOrientation = inverseMainOrientation(group)
            .mul(cargo.logicalPose().orientation());
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        try {
            return pipeline.addConstraint(
                group.main,
                cargo,
                new FixedConstraintConfiguration(mainAnchor, cargoAnchor, relativeOrientation)
            );
        } catch (RuntimeException exception) {
            CargoVerseMod.LOGGER.warn("[CargoRail] Failed to create Fixed rail constraint", exception);
            return null;
        }
    }

    static boolean withinHoldingRange(RailGroup group, Projection projection) {
        return projection != null
            && projection.t() >= group.minT - DETACH_MARGIN
            && projection.t() <= group.maxT + DETACH_MARGIN
            && projection.lateralDistance() <= MAX_LATERAL_HOLD_ERROR;
    }

    static boolean captureVelocitySafe(ServerLevel level,
                                               RailGroup group,
                                               ServerSubLevel cargo,
                                               CargoRailBlockEntity interfaceEntity,
                                               Projection projection) {
        Vec3 railLocal = toVec3(projection.railAnchorLocal());
        Vec3 interfaceLocal = toVec3(projection.interfaceLocal());
        Vec3 railVelocity = group.main == null
            ? Vec3.ZERO
            : Sable.HELPER.getVelocity(level, group.main, railLocal);
        Vec3 cargoVelocity = Sable.HELPER.getVelocity(level, cargo, interfaceLocal);
        if (railVelocity.distanceTo(cargoVelocity) > MAX_CAPTURE_RELATIVE_SPEED) return false;
        Vector3d railAngularVelocity = group.main == null
            ? new Vector3d()
            : new Vector3d(group.main.latestAngularVelocity);
        return railAngularVelocity
            .sub(cargo.latestAngularVelocity)
            .length() <= MAX_CAPTURE_RELATIVE_ANGULAR_SPEED;
    }

    static Projection projectInterface(ServerLevel level,
                                               RailGroup group,
                                               CargoRailBlockEntity interfaceEntity) {
        if (group.path != null) return projectInterfaceToPath(level, group, interfaceEntity);
        Vector3d globalOrigin = projectGlobal(level, group.originLocal);
        Vector3d globalAxisEnd = projectGlobal(level, new Vector3d(group.originLocal).add(group.axisLocal));
        Vector3d globalAxis = globalAxisEnd.sub(globalOrigin, new Vector3d());
        if (globalAxis.lengthSquared() < 1.0E-8D) return null;
        globalAxis.normalize();
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        // The piston head (FACING) is the sole active surface. This only selects
        // the positional anchor; capture deliberately applies no angle or
        // orientation compatibility checks at this stage.
        Vector3d interfaceGlobal = projectGlobal(level, interfaceLocal);
        double t = new Vector3d(interfaceGlobal).sub(globalOrigin).dot(globalAxis);
        Vector3d closest = new Vector3d(globalOrigin).fma(t, globalAxis);
        Vector3d railAnchorLocal = new Vector3d(group.originLocal).fma(t, group.axisLocal);
        return new Projection(t, closest.distance(interfaceGlobal), globalOrigin, globalAxis,
            interfaceLocal, interfaceGlobal, closest, railAnchorLocal, new Vector3d(group.axisLocal),
            new Vector3d(0.0D, 1.0D, 0.0D),
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign(level, interfaceEntity, globalAxis));
    }

    static Projection projectInterfaceToPath(ServerLevel level, RailGroup group,
                                                      CargoRailBlockEntity interfaceEntity) {
        Vector3d interfaceLocal = interfaceAnchorLocal(interfaceEntity);
        Vector3d interfaceGlobal = projectGlobal(level, interfaceLocal);
        Vector3d mainLocal = group.main == null ? new Vector3d(interfaceGlobal)
            : group.main.logicalPose().transformPositionInverse(interfaceGlobal, new Vector3d());
        CargoRailPathGeometry.Hit hit = group.path.project(mainLocal);
        Vector3d closestGlobal = projectGlobal(level, hit.point);
        Vector3d globalAxisEnd = projectGlobal(level, new Vector3d(hit.point).add(hit.tangent));
        Vector3d globalAxis = globalAxisEnd.sub(closestGlobal, new Vector3d()).normalize();
        Vector3d globalNormalEnd = projectGlobal(level, new Vector3d(hit.point).add(hit.normal));
        Vector3d globalNormal = globalNormalEnd.sub(closestGlobal, new Vector3d()).normalize();
        return new Projection(hit.distanceAlong, closestGlobal.distance(interfaceGlobal),
            projectGlobal(level, group.originLocal), globalAxis, interfaceLocal, interfaceGlobal,
            closestGlobal, hit.point, hit.tangent, hit.normal,
            interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING),
            interfaceAxisSign(level, interfaceEntity, globalAxis));
    }

    static Quaterniond frameForAxes(Vector3d axis, Vector3d normal) {
        Vector3d x = new Vector3d(axis).normalize();
        Vector3d y = projectedOntoPlane(new Vector3d(normal), x);
        if (y.lengthSquared() < 1.0E-8D) y.set(0.0D, 0.0D, 1.0D);
        y.normalize();
        return frameFromXY(x, y);
    }

    /**
     * Deterministic interface-local constraint frame. X is always the model's
     * S/N axis (optionally reversed to preserve the unsigned rail direction),
     * Y is opposite the active U face, and Z is therefore the E/W axis. This
     * frame depends only on block state, never on accumulated rigid-body pose.
     */
    static Quaterniond interfaceFrame(Direction facing, double axisSign) {
        Vector3d x = interfaceReferenceLocal(facing).mul(axisSign < 0.0D ? -1.0D : 1.0D);
        Vector3d y = new Vector3d(-facing.getStepX(), -facing.getStepY(), -facing.getStepZ());
        return frameFromXY(x, y);
    }

    /** Builds a right-handed frame directly, including the exact -Y case. */
    static Quaterniond frameFromXY(Vector3d xAxis, Vector3d yAxis) {
        Vector3d x = new Vector3d(xAxis).normalize();
        Vector3d y = projectedOntoPlane(new Vector3d(yAxis), x).normalize();
        Vector3d z = new Vector3d(x).cross(y).normalize();
        // Recompute Y to eliminate accumulated non-orthogonality while keeping
        // X x Y = Z. Columns are the local basis expressed in parent space.
        y.set(new Vector3d(z).cross(x)).normalize();
        Matrix3d basis = new Matrix3d();
        basis.setColumn(0, x); basis.setColumn(1, y); basis.setColumn(2, z);
        return new Quaterniond().setFromNormalized(basis).normalize();
    }

    static double interfaceAxisSign(ServerLevel level,
                                            CargoRailBlockEntity interfaceEntity,
                                            Vector3d globalRailAxis) {
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        Vector3d sn = globalDirection(level, center(interfaceEntity.getBlockPos()),
            interfaceReferenceLocal(facing));
        return sn != null && sn.dot(globalRailAxis) < 0.0D ? -1.0D : 1.0D;
    }

    static Vector3d interfaceAnchorLocal(CargoRailBlockEntity interfaceEntity) {
        Vector3d center = center(interfaceEntity.getBlockPos());
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        return center.fma(0.5D,
            new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ()));
    }

    static BlockPos nearestMember(ServerLevel level, RailGroup group, BlockPos interfacePos) {
        Vec3 interfaceGlobal = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(interfacePos));
        return group.members.stream()
            .min((first, second) -> Double.compare(
                Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(first)).distanceToSqr(interfaceGlobal),
                Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(second)).distanceToSqr(interfaceGlobal)
            ))
            .orElse(group.controller);
    }

    static Vector3d projectGlobal(ServerLevel level, Vector3d local) {
        // Keep all rail geometry on the same proven conversion path used by
        // freight magnets and docking connectors. The JOML overload has
        // different destination semantics and must not be used as a positional
        // transform here.
        Vec3 projected = Sable.HELPER.projectOutOfSubLevel(level, toVec3(local));
        return new Vector3d(projected.x, projected.y, projected.z);
    }

    static Quaterniond mainOrientation(RailGroup group) {
        return group.main == null
            ? new Quaterniond()
            : new Quaterniond(group.main.logicalPose().orientation());
    }

    static Quaterniond inverseMainOrientation(RailGroup group) {
        return mainOrientation(group).invert();
    }

    static SubLevel subLevel(CargoRailBlockEntity blockEntity) {
        return blockEntity == null || blockEntity.getLevel() == null
            ? null
            : Sable.HELPER.getContaining(blockEntity.getLevel(), blockEntity.getBlockPos());
    }

    static boolean isCompatibleRail(CargoRailBlockEntity blockEntity,
                                            Direction.Axis axis,
                                            SubLevel owner) {
        return isRail(blockEntity)
            && blockEntity.getBlockState().getValue(CargoRailBlock.AXIS) == axis
            && sameSubLevel(subLevel(blockEntity), owner);
    }

    static boolean isRail(CargoRailBlockEntity blockEntity) {
        return blockEntity != null
            && !blockEntity.isRemoved()
            && blockEntity.getBlockState().getBlock() instanceof CargoRailBlock;
    }

    static boolean isInterface(CargoRailBlockEntity blockEntity) {
        return blockEntity != null
            && !blockEntity.isRemoved()
            && blockEntity.getBlockState().getBlock() instanceof CargoRailInterfaceBlock;
    }

    static boolean sameSubLevel(SubLevel first, SubLevel second) {
        if (first == second) return true;
        if (first == null || second == null) return false;
        return first.getUniqueId() != null && first.getUniqueId().equals(second.getUniqueId());
    }

    static Direction[] axisDirections(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Direction[]{Direction.WEST, Direction.EAST};
            case Y -> new Direction[]{Direction.DOWN, Direction.UP};
            case Z -> new Direction[]{Direction.NORTH, Direction.SOUTH};
        };
    }

    static Vector3d axisVector(Direction.Axis axis) {
        return switch (axis) {
            case X -> new Vector3d(1.0D, 0.0D, 0.0D);
            case Y -> new Vector3d(0.0D, 1.0D, 0.0D);
            case Z -> new Vector3d(0.0D, 0.0D, 1.0D);
        };
    }

    static Vector3d center(BlockPos pos) {
        return new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    static Vector3d railAxisOrigin(BlockPos pos, Direction.Axis axis) {
        return axis == Direction.Axis.Y
            ? center(pos)
            : new Vector3d(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
    }

    static Vec3 toVec3(Vector3d vector) {
        return new Vec3(vector.x, vector.y, vector.z);
    }

    static Vector3d projectedOntoPlane(Vector3d vector, Vector3d normal) {
        return vector.sub(new Vector3d(normal).mul(vector.dot(normal)));
    }

    static Vector3d interfaceReferenceLocal(Direction facing) {
        // FACING is the model's U normal. This perpendicular reference is its
        // S/N axis after applying the same six-way block-state transform.
        Direction reference = facing.getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
        return new Vector3d(reference.getStepX(), reference.getStepY(), reference.getStepZ());
    }

    static boolean interfaceAxisCompatible(ServerLevel level,
                                                   CargoRailBlockEntity interfaceEntity,
                                                   Projection projection) {
        Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
        Vector3d snAxis = globalDirection(level, center(interfaceEntity.getBlockPos()),
            interfaceReferenceLocal(facing));
        if (snAxis == null) return false;
        return Math.abs(snAxis.dot(projection.globalAxis())) >= MIN_INTERFACE_RAIL_AXIS_DOT;
    }

    static Vector3d globalDirection(ServerLevel level, Vector3d localOrigin, Vector3d localDirection) {
        Vector3d start = projectGlobal(level, localOrigin);
        Vector3d end = projectGlobal(level, new Vector3d(localOrigin).add(localDirection));
        Vector3d result = end.sub(start, new Vector3d());
        return result.lengthSquared() < 1.0E-8D ? null : result.normalize();
    }
}
