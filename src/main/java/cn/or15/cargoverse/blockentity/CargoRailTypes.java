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

/** Rail runtime state models and the short-lived capture alignment transition. */
final class CargoRailTypes {
    private CargoRailTypes() {}

    static final class RailConnection {
        final ServerSubLevel cargo;
        final UUID mainId;
        UUID pathId;
        BlockPos groupController;
        BlockPos railMemberPos;
        final BlockPos interfacePos;
        RailConnectionState state;
        PhysicsConstraintHandle handle;
        CargoRailAlignment alignment;
        final Map<UUID, RailMassOverride> massOverrides = new HashMap<>();
        long nextCenterWarningNanos;

        RailConnection(ServerSubLevel cargo, UUID mainId, UUID pathId, BlockPos groupController, BlockPos railMemberPos,
                       BlockPos interfacePos, RailConnectionState state,
                       PhysicsConstraintHandle handle, CargoRailAlignment alignment) {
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

        RailGroup(ServerSubLevel main, UUID pathId, Direction.Axis axis, Vector3d axisLocal,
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

        RailGroupId id() {
            return new RailGroupId(this.mainId, this.pathId);
        }
    }

    record RailTransition(RailGroup group, Projection projection) {}
}
