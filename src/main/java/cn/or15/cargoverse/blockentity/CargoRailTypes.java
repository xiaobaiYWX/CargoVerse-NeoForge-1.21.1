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

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;

import static cn.or15.cargoverse.blockentity.CargoRailManager.*;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;

/** Rail runtime state models and the short-lived capture alignment transition. */
final class CargoRailTypes {
    private CargoRailTypes() {}

    /** Short-lived Fixed constraints that move the captured interface onto the rail before locking/sliding. */
    static final class RailAlignment {
        private final double railT;
        private final Vector3d railAnchorLocal;
        private final Vector3d interfaceLocal;
        private final Vector3d initialRelativePosition;
        private final Quaterniond initialRelativeOrientation;
        private final Quaterniond targetRelativeOrientation;
        private int ticksRemaining = ALIGNMENT_TICKS;

        private RailAlignment(double railT, Vector3d railAnchorLocal,
                              Vector3d interfaceLocal,
                              Vector3d initialRelativePosition,
                              Quaterniond initialRelativeOrientation,
                              Quaterniond targetRelativeOrientation) {
            this.railT = railT;
            this.railAnchorLocal = railAnchorLocal;
            this.interfaceLocal = interfaceLocal;
            this.initialRelativePosition = initialRelativePosition;
            this.initialRelativeOrientation = initialRelativeOrientation;
            this.targetRelativeOrientation = targetRelativeOrientation;
        }

        static RailAlignment create(ServerLevel level,
                                    RailGroup group,
                                    ServerSubLevel cargo,
                                    CargoRailBlockEntity interfaceEntity,
                                    Projection projection) {
            Direction facing = interfaceEntity.getBlockState().getValue(CargoRailInterfaceBlock.FACING);
            Quaterniond initialOrientation = inverseMainOrientation(group)
                .mul(cargo.logicalPose().orientation());
            // The exact target body pose follows directly from the same two
            // local frames subsequently handed to Generic. This is valid for
            // every mounting plane and avoids composing world-space corrective
            // rotations with sub-level-local rotations.
            Quaterniond railFrame = frameForAxes(projection.axisLocal, projection.normalLocal);
            Quaterniond cargoFrame = interfaceFrame(facing, projection.interfaceAxisSign);
            Quaterniond targetOrientation = new Quaterniond(railFrame)
                .mul(new Quaterniond(cargoFrame).invert()).normalize();

            // FixedConstraint anchors are body-local. Convert the initial
            // world-space separation into cargo-local coordinates before it is
            // used to make the first alignment step position-preserving.
            Vector3d initialPosition = new Vector3d(projection.closestGlobal)
                .sub(projection.interfaceGlobal);
            new Quaterniond(cargo.logicalPose().orientation()).invert().transform(initialPosition);
            return new RailAlignment(projection.t, new Vector3d(projection.railAnchorLocal),
                new Vector3d(projection.interfaceLocal), initialPosition,
                initialOrientation, targetOrientation);
        }

        PhysicsConstraintHandle step(ServerLevel level, RailGroup group, ServerSubLevel cargo) {
            double progress = 1.0D - (this.ticksRemaining - 1.0D) / ALIGNMENT_TICKS;
            double rotationProgress = Math.max(0.0D, Math.min(1.0D, progress * 2.0D));
            Vector3d railAnchor = new Vector3d(this.railAnchorLocal);
            Vector3d cargoAnchor = new Vector3d(this.interfaceLocal)
                .fma(1.0D - progress, this.initialRelativePosition);
            Quaterniond relativeOrientation = new Quaterniond(this.initialRelativeOrientation)
                .slerp(this.targetRelativeOrientation, rotationProgress);
            try {
                PhysicsConstraintHandle handle = SubLevelContainer.getContainer(level).physicsSystem().getPipeline()
                    .addConstraint(group.main, cargo,
                        new FixedConstraintConfiguration(railAnchor, cargoAnchor, relativeOrientation));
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

    static final class RailConnection {
        final ServerSubLevel cargo;
        final UUID mainId;
        UUID pathId;
        BlockPos groupController;
        BlockPos railMemberPos;
        final BlockPos interfacePos;
        RailConnectionState state;
        PhysicsConstraintHandle handle;
        RailAlignment alignment;
        final Map<UUID, RailMassOverride> massOverrides = new HashMap<>();
        long nextCenterWarningNanos;

        RailConnection(ServerSubLevel cargo, UUID mainId, UUID pathId, BlockPos groupController, BlockPos railMemberPos,
                       BlockPos interfacePos, RailConnectionState state,
                       PhysicsConstraintHandle handle, RailAlignment alignment) {
            this.cargo = cargo;
            this.mainId = mainId;
            this.pathId = pathId;
            this.groupController = groupController;
            this.railMemberPos = railMemberPos;
            this.interfacePos = interfacePos;
            this.state = state;
            this.handle = handle;
            this.alignment = alignment;
        }
    }

    static final class RailMassOverride {
        ServerSubLevel body;
        boolean applied;
        double appliedMass;
        Matrix3d appliedInertiaTensor;

        RailMassOverride(ServerSubLevel body) {
            this.body = body;
        }
    }

    enum RailConnectionState {
        ALIGNING,
        SLIDING_GENERIC,
        LOCKED_FIXED
    }

    record Cooldown(RailGroupId groupId, long untilTick) {
    }

    record Projection(double t,
                              double lateralDistance,
                              Vector3d globalOrigin,
                              Vector3d globalAxis,
                              Vector3d interfaceLocal,
                              Vector3d interfaceGlobal,
                              Vector3d closestGlobal,
                              Vector3d railAnchorLocal,
                              Vector3d axisLocal,
                              Vector3d normalLocal,
                              Direction interfaceFacing,
                              double interfaceAxisSign) {
    }

    record RailGroupId(UUID mainId, UUID pathId) {
    }

    /** A capture point exists only at a path end whose node has one connected path. */
    record RailEndpoint(RailGroup group, BlockPos node, double t) {
    }

    record InterfaceCandidate(CargoRailBlockEntity entity,
                                      ServerSubLevel cargo,
                                      UUID cargoId,
                                      Vector3d globalPosition) {
    }

    /** Coarse world-space cell used only for endpoint capture candidates. */
    record SpatialCell(int x, int y, int z) {
        static SpatialCell of(Vector3d position) {
            return new SpatialCell(
                Mth.floor(position.x / INTERFACE_INDEX_CELL_SIZE),
                Mth.floor(position.y / INTERFACE_INDEX_CELL_SIZE),
                Mth.floor(position.z / INTERFACE_INDEX_CELL_SIZE)
            );
        }

        SpatialCell offset(int dx, int dy, int dz) {
            return new SpatialCell(this.x + dx, this.y + dy, this.z + dz);
        }
    }

    enum RestoreResult {
        SUCCESS,
        RETRY,
        DROP
    }

    static final class RailGroup {
        final ServerSubLevel main;
        final UUID mainId;
        final UUID pathId;
        final Direction.Axis axis;
        final Vector3d axisLocal;
        final Vector3d originLocal;
        final double minT;
        final double maxT;
        final List<BlockPos> members;
        final BlockPos controller;
        final CargoRailPathGeometry path;

        private RailGroup(ServerSubLevel main, UUID pathId, Direction.Axis axis, Vector3d axisLocal,
                          Vector3d originLocal, double minT, double maxT,
                          List<BlockPos> members, BlockPos controller,
                          CargoRailPathGeometry path) {
            this.main = main;
            this.mainId = main == null ? STATIC_WORLD_ID : main.getUniqueId();
            this.pathId = pathId;
            this.axis = axis;
            this.axisLocal = axisLocal;
            this.originLocal = originLocal;
            this.minT = minT;
            this.maxT = maxT;
            this.members = List.copyOf(members);
            this.controller = controller;
            this.path = path;
        }

        static RailGroup create(ServerSubLevel main, Direction.Axis axis, List<BlockPos> members) {
            BlockPos controller = members.stream().min(BlockPos::compareTo).orElseThrow();
            Vector3d axisLocal = axisVector(axis);
            Vector3d origin = railAxisOrigin(controller, axis);
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (BlockPos member : members) {
                double t = new Vector3d(center(member)).sub(origin).dot(axisLocal);
                min = Math.min(min, t - 0.5D);
                max = Math.max(max, t + 0.5D);
            }
            return new RailGroup(main, UUID.randomUUID(), axis, axisLocal, origin, min, max, members, controller, null);
        }

        static RailGroup createPath(ServerSubLevel main, CargoRailPathSavedData.Path stored,
                                    List<BlockPos> ownedMembers) {
            BlockPos controller = ownedMembers.stream().min(BlockPos::compareTo).orElseThrow();
            CargoRailPathGeometry path = CargoRailPathGeometry.create(stored);
            Vector3d startAxis = new Vector3d(path.startTangent);
            Direction.Axis axis = dominantAxis(startAxis);
            return new RailGroup(main, stored.id(), axis, startAxis, new Vector3d(path.start), 0.0D,
                path.totalLength, ownedMembers, controller, path);
        }

        RailGroupId id() {
            return new RailGroupId(this.mainId, this.pathId);
        }
    }

    static Direction.Axis dominantAxis(Vector3d vector) {
        double x=Math.abs(vector.x), y=Math.abs(vector.y), z=Math.abs(vector.z);
        return x >= y && x >= z ? Direction.Axis.X : y >= z ? Direction.Axis.Y : Direction.Axis.Z;
    }

    record RailTransition(RailGroup group, Projection projection) {}
}

