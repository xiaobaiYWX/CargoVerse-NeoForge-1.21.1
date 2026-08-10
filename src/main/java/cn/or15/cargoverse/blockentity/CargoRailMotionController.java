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

import static cn.or15.cargoverse.blockentity.CargoRailManager.*;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

import static cn.or15.cargoverse.blockentity.CargoRailManager.*;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.*;
import static cn.or15.cargoverse.blockentity.CargoRailTypes.*;

/** Owns rail damping and temporary center-of-mass overrides. */
final class CargoRailMotionController {
    private final CargoRailLevelRuntime runtime;

    CargoRailMotionController(CargoRailLevelRuntime runtime) {
        this.runtime = runtime;
    }

    void applySlidingDamping(ServerLevel level) {
        PhysicsPipeline pipeline = SubLevelContainer.getContainer(level).physicsSystem().getPipeline();
        for (RailConnection connection : this.runtime.connections.values()) {
            if (connection.state == RailConnectionState.ALIGNING
                || connection.handle == null
                || !connection.handle.isValid()
                || connection.cargo.isRemoved()) {
                if (connection.state != RailConnectionState.ALIGNING) {
                    this.restoreRailCenterOfMass(connection);
                }
                continue;
            }

            RailGroup group = this.runtime.findHoldingGroup(level, connection);
            CargoRailBlockEntity interfaceEntity = this.runtime.interfaces.get(connection.interfacePos);
            if (group == null || !group.mainId.equals(connection.mainId)
                || !isInterface(interfaceEntity)
                || subLevel(interfaceEntity) != connection.cargo) {
                this.restoreRailCenterOfMass(connection);
                continue;
            }

            Projection projection = projectInterface(level, group, interfaceEntity);
            if (projection == null || !withinHoldingRange(group, projection)) {
                this.restoreRailCenterOfMass(connection);
                continue;
            }
            if (this.applyRailCenterOfMass(level, connection, projection)) {
                projection = projectInterface(level, group, interfaceEntity);
                if (projection == null) continue;
            }
            if (connection.state != RailConnectionState.SLIDING_GENERIC) continue;
            updateSlidingFrame(connection, group, projection);
            Vec3 railLocal = toVec3(projection.railAnchorLocal());
            Vec3 cargoLocal = toVec3(projection.interfaceLocal());
            Vec3 railVelocity = group.main == null
                ? Vec3.ZERO
                : Sable.HELPER.getVelocity(level, group.main, railLocal);
            Vec3 cargoVelocity = Sable.HELPER.getVelocity(level, connection.cargo, cargoLocal);
            Vector3d relativeVelocity = new Vector3d(
                cargoVelocity.x - railVelocity.x,
                cargoVelocity.y - railVelocity.y,
                cargoVelocity.z - railVelocity.z
            );
            double axialSpeed = relativeVelocity.dot(projection.globalAxis());
            double correctionSpeed = Math.abs(axialSpeed) <= RAIL_DAMPING_STOP_THRESHOLD
                ? -axialSpeed
                : -axialSpeed * (1.0D - RAIL_DAMPING_RETAINED_VELOCITY);
            if (Math.abs(correctionSpeed) < 1.0E-8D) continue;

            pipeline.addLinearAndAngularVelocity(
                connection.cargo,
                new Vector3d(projection.globalAxis()).mul(correctionSpeed),
                new Vector3d()
            );
            pipeline.wakeUp(connection.cargo);
        }
    }

    /**
     * While attached to a rail, make the interface anchor the rigid body's
     * temporary virtual COM. Sable's merged tracker performs
     * the required pose compensation when the new COM is uploaded, so the
     * structure does not jump in world space. Mass and inertia are left
     * untouched to avoid accumulating parallel-axis errors.
     *
     * @return true when the COM changed and callers should re-project.
     */
    private boolean applyRailCenterOfMass(ServerLevel level, RailConnection connection,
                                          Projection projection) {
        UUID rootId = connection.cargo.getUniqueId();
        if (rootId == null) {
            // A SubLevel without a stable identity cannot safely own a COM override:
            // it could neither be indexed nor restored after reload.
            return this.restoreRailCenterOfMass(connection);
        }
        Map<UUID, ServerSubLevel> desiredBodies = new HashMap<>();
        desiredBodies.put(rootId, connection.cargo);
        // Deliberately query exactly once from the slider root. Neighbours
        // are not expanded, so A -> B -> C maintains B but never C.
        for (ServerSubLevel neighbor : CargoFixedConstraintIndex.directNeighbors(level, rootId)) {
            UUID neighborId = neighbor.getUniqueId();
            if (neighborId != null && !neighborId.equals(rootId)
                && !neighborId.equals(connection.mainId)) {
                desiredBodies.put(neighborId, neighbor);
            }
        }

        for (UUID staleId : new ArrayList<>(connection.massOverrides.keySet())) {
            if (!desiredBodies.containsKey(staleId)) {
                restoreRailCenterOfMass(connection, staleId,
                    connection.massOverrides.get(staleId));
            }
        }

        boolean rootChanged = false;
        for (Map.Entry<UUID, ServerSubLevel> entry : desiredBodies.entrySet()) {
            ServerSubLevel body = entry.getValue();
            Vector3d target = entry.getKey().equals(rootId)
                ? new Vector3d(projection.interfaceLocal())
                : body.logicalPose().transformPositionInverse(
                    new Vector3d(projection.interfaceGlobal()), new Vector3d());
            boolean changed = applyRailCenterOfMass(connection, entry.getKey(), body, target);
            if (entry.getKey().equals(rootId)) rootChanged = changed;
        }
        return rootChanged;
    }

    private boolean applyRailCenterOfMass(RailConnection connection, UUID bodyId,
                                          ServerSubLevel body, Vector3d target) {
        RailMassOverride override = connection.massOverrides.computeIfAbsent(bodyId,
            ignored -> new RailMassOverride(body));
        try {
            if (!target.isFinite() || !hasLivePhysicsBody(body)) return false;
            MassTracker live = body.getSelfMassTracker();
            MassTrackerAccessor tracker = (MassTrackerAccessor) (Object) live;
            boolean naturalStateChanged = !override.applied || !sameMassState(override, live);
            if (naturalStateChanged) {
                MassTracker natural = rebuildNaturalMassTracker(body);
                if (natural.getCenterOfMass() == null) return false;
                copyMassState(natural, tracker);
            }
            Vector3d current = tracker.cargoverse$getCenterOfMass();
            if (current == null || !current.isFinite()) return false;
            if (!naturalStateChanged && current.distanceSquared(target) <= 1.0E-12D) return false;
            tracker.cargoverse$setCenterOfMass(target);
            body.updateMergedMassData(0.0F);
            override.applied = true;
            override.body = body;
            rememberAppliedMassState(override, live);
            return true;
        } catch (RuntimeException exception) {
            override.applied = true;
            warnCenterOfMass(connection,
                "[CargoRail] Failed to apply temporary rail center of mass", exception);
            return false;
        }
    }

    boolean restoreRailCenterOfMass(RailConnection connection) {
        boolean restored = false;
        for (UUID bodyId : new ArrayList<>(connection.massOverrides.keySet())) {
            restored |= restoreRailCenterOfMass(connection, bodyId,
                connection.massOverrides.get(bodyId));
        }
        return restored;
    }

    private boolean restoreRailCenterOfMass(RailConnection connection, UUID bodyId,
                                            RailMassOverride override) {
        if (override == null || !override.applied) {
            connection.massOverrides.remove(bodyId);
            return false;
        }
        try {
            ServerSubLevel body = override.body;
            MassTrackerAccessor tracker = (MassTrackerAccessor) (Object) body.getSelfMassTracker();
            copyMassState(rebuildNaturalMassTracker(body), tracker);
            if (hasLivePhysicsBody(body)) body.updateMergedMassData(0.0F);
            connection.massOverrides.remove(bodyId);
            return true;
        } catch (RuntimeException exception) {
            warnCenterOfMass(connection,
                "[CargoRail] Failed to restore rail center of mass", exception);
            return false;
        }
    }

    private static void warnCenterOfMass(RailConnection connection, String message,
                                         RuntimeException exception) {
        long now = System.nanoTime();
        if (now < connection.nextCenterWarningNanos) return;
        connection.nextCenterWarningNanos = now + 10_000_000_000L;
        CargoVerseMod.LOGGER.warn(message, exception);
    }

    private static MassTracker rebuildNaturalMassTracker(ServerSubLevel cargo) {
        return MassTracker.build(new LevelAccelerator(cargo.getLevel()), cargo.getPlot().getBoundingBox());
    }

    private static boolean hasLivePhysicsBody(ServerSubLevel cargo) {
        if (cargo == null || cargo.isRemoved() || cargo.getLevel() == null) return false;
        try {
            var physicsSystem = SubLevelContainer.getContainer(cargo.getLevel()).physicsSystem();
            var handle = physicsSystem.getPhysicsHandle(cargo);
            return handle != null && handle.isValid();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static void copyMassState(MassTracker source, MassTrackerAccessor target) {
        target.cargoverse$setMass(source.getMass());
        target.cargoverse$setInverseMass(source.getInverseMass());
        target.cargoverse$setInertiaTensor(new Matrix3d(source.getInertiaTensor()));
        target.cargoverse$setInverseInertiaTensor(new Matrix3d(source.getInverseInertiaTensor()));
        target.cargoverse$setCenterOfMass(source.getCenterOfMass() == null
            ? null : new Vector3d(source.getCenterOfMass()));
    }

    private static boolean sameMassState(RailMassOverride override, MassTracker tracker) {
        return Double.doubleToLongBits(override.appliedMass) == Double.doubleToLongBits(tracker.getMass())
            && override.appliedInertiaTensor != null
            && matrixEquals(override.appliedInertiaTensor, tracker.getInertiaTensor(), 1.0E-8D);
    }

    private static void rememberAppliedMassState(RailMassOverride override, MassTracker tracker) {
        override.appliedMass = tracker.getMass();
        override.appliedInertiaTensor = new Matrix3d(tracker.getInertiaTensor());
    }

    private static boolean matrixEquals(Matrix3d left, org.joml.Matrix3dc right, double epsilon) {
        return Math.abs(left.m00() - right.m00()) <= epsilon
            && Math.abs(left.m01() - right.m01()) <= epsilon
            && Math.abs(left.m02() - right.m02()) <= epsilon
            && Math.abs(left.m10() - right.m10()) <= epsilon
            && Math.abs(left.m11() - right.m11()) <= epsilon
            && Math.abs(left.m12() - right.m12()) <= epsilon
            && Math.abs(left.m20() - right.m20()) <= epsilon
            && Math.abs(left.m21() - right.m21()) <= epsilon
            && Math.abs(left.m22() - right.m22()) <= epsilon;
    }

    private void updateSlidingFrame(RailConnection connection, RailGroup group, Projection projection) {
        if (group.path == null || !(connection.handle instanceof GenericConstraintHandle generic)) return;
        Quaterniond railFrame = frameForAxes(projection.axisLocal(), projection.normalLocal());
        // Both frames are rebuilt from authoritative geometry, never from
        // the previous rigid-body orientation. This prevents a small
        // solver error from becoming the baseline of the next bend.
        generic.setFrame1(new Vector3d(projection.railAnchorLocal()), railFrame);
        generic.setFrame2(new Vector3d(projection.interfaceLocal()),
            interfaceFrame(projection.interfaceFacing(), projection.interfaceAxisSign()));
    }
}
