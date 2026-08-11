package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createFixedConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createSlidingConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAxisCompatible;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.nearestMember;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.withinHoldingRange;

/** Validates, switches, persists, and releases live rail connections. */
final class CargoRailConnectionLifecycle {
    private final CargoRailConnectionContext context;
    private final CargoRailTransitionService transitions;

    CargoRailConnectionLifecycle(CargoRailConnectionContext context, CargoRailTransitionService transitions) {
        this.context = context;
        this.transitions = transitions;
    }

    void validate(ServerLevel level, RailGroup group, long gameTime) {
        List<BlockPos> releases = new ArrayList<>();
        for (Map.Entry<BlockPos, RailConnection> entry : this.context.connectionsForPath(group.pathId).entrySet()) {
            RailConnection connection = entry.getValue();
            CargoRailBlockEntity interfaceEntity = this.context.interfaceAt(connection.interfacePos);
            if (!isInterface(interfaceEntity) || !(subLevel(interfaceEntity) instanceof ServerSubLevel cargo)
                || connection.cargo != cargo) {
                releases.add(entry.getKey());
                continue;
            }
            Projection projection = projectInterface(level, group, interfaceEntity);
            if (connection.state == RailConnectionState.ALIGNING) {
                validateAlignment(level, group, connection, cargo, interfaceEntity, projection, releases);
                continue;
            }
            boolean powered = this.context.isGroupPowered(group);
            if (connection.handle == null || !connection.handle.isValid()) {
                releases.add(entry.getKey());
            } else if (connection.state == RailConnectionState.LOCKED_FIXED) {
                if (powered && (!withinHoldingRange(group, projection)
                    || !switchToGeneric(level, connection, group, cargo, interfaceEntity, projection))) {
                    releases.add(entry.getKey());
                }
            } else if (powered && this.transitions.switchIfBetter(level, connection, group, interfaceEntity, projection)) {
                continue;
            } else if (!withinHoldingRange(group, projection)) {
                releases.add(entry.getKey());
            } else if (!powered && !switchToFixed(level, connection, group, cargo, interfaceEntity, projection)) {
                releases.add(entry.getKey());
            } else if (powered && Math.floorMod(gameTime, 20L) == 0L) {
                persist(level, group, connection, projection.t());
            }
        }
        for (BlockPos interfacePos : releases) {
            CargoRailBlockEntity endpoint = this.context.interfaceAt(interfacePos);
            Projection projection = isInterface(endpoint) ? projectInterface(level, group, endpoint) : null;
            boolean realDetach = projection != null && !withinHoldingRange(group, projection);
            release(level, interfacePos, gameTime, group.id(), realDetach);
        }
    }

    RailGroup findHoldingGroup(ServerLevel level, RailConnection connection) {
        RailGroup group = this.context.groupForPath(connection.pathId);
        if (group == null || !group.mainId.equals(connection.mainId)) return null;
        CargoRailBlockEntity interfaceEntity = this.context.interfaceAt(connection.interfacePos);
        if (!isInterface(interfaceEntity)) return null;
        return withinHoldingRange(group, projectInterface(level, group, interfaceEntity)) ? group : null;
    }

    void releaseByInterface(ServerLevel level, BlockPos interfacePos, long gameTime, boolean removePersistent) {
        if (this.context.connectionAt(interfacePos) != null) release(level, interfacePos, gameTime, null, removePersistent);
    }

    void persistBeforeUnload(ServerLevel level, BlockPos interfacePos) {
        RailConnection connection = this.context.connectionAt(interfacePos);
        CargoRailBlockEntity interfaceEntity = this.context.interfaceAt(interfacePos);
        if (connection == null || !isInterface(interfaceEntity)) return;
        RailGroup group = this.context.groupForPath(connection.pathId);
        if (group == null) return;
        Projection projection = projectInterface(level, group, interfaceEntity);
        if (projection != null && withinHoldingRange(group, projection)) persist(level, group, connection, projection.t());
    }

    void release(ServerLevel level, BlockPos interfacePos, long gameTime, RailGroupId groupId,
                 boolean removePersistent) {
        RailConnection connection = this.context.connectionAt(interfacePos);
        if (connection != null) this.context.unindexConnection(connection);
        if (connection != null && connection.handle != null && connection.handle.isValid()) connection.handle.remove();
        if (connection != null) this.context.restoreRailCenterOfMass(connection);
        if (removePersistent && level != null) {
            CargoRailAttachmentSavedData.get(level).removeInterface(interfacePos);
            this.context.removeRestore(interfacePos);
        } else if (!removePersistent && level != null) {
            CargoRailAttachmentSavedData.Attachment attachment = CargoRailAttachmentSavedData.get(level).find(interfacePos);
            if (attachment != null) this.context.enqueueRestore(interfacePos, attachment, gameTime + 1L);
        }
        if (connection != null && groupId != null) this.context.addCaptureCooldown(interfacePos, groupId, gameTime);
    }

    void persist(ServerLevel level, RailGroup group, RailConnection connection, Double projectionT) {
        if (projectionT == null || !Double.isFinite(projectionT) || connection.cargo.getUniqueId() == null) return;
        connection.railMemberPos = nearestMember(level, group, connection.interfacePos);
        CargoRailAttachmentSavedData.get(level).put(new CargoRailAttachmentSavedData.Attachment(
            connection.cargo.getUniqueId(), group.mainId, group.pathId, connection.interfacePos,
            connection.railMemberPos, group.axis));
        this.context.removeRestore(connection.interfacePos);
    }

    private void validateAlignment(ServerLevel level, RailGroup group, RailConnection connection,
                                   ServerSubLevel cargo, CargoRailBlockEntity interfaceEntity,
                                   Projection projection, List<BlockPos> releases) {
        if (connection.alignment == null || !withinHoldingRange(group, projection)) {
            releases.add(connection.interfacePos);
            return;
        }
        if (connection.handle != null && connection.handle.isValid()) connection.handle.remove();
        connection.handle = connection.alignment.step(level, group, cargo);
        if (connection.handle == null) {
            releases.add(connection.interfacePos);
            return;
        }
        if (!connection.alignment.isDone()) return;
        connection.handle.remove();
        Projection finalProjection = projectInterface(level, group, interfaceEntity);
        if (!withinHoldingRange(group, finalProjection)
            || !interfaceAxisCompatible(level, interfaceEntity, finalProjection)) {
            releases.add(connection.interfacePos);
            return;
        }
        boolean powered = this.context.isGroupPowered(group);
        connection.handle = powered ? createSlidingConstraint(level, group, cargo, finalProjection)
            : createFixedConstraint(level, group, cargo, finalProjection);
        if (connection.handle == null) {
            releases.add(connection.interfacePos);
            return;
        }
        connection.state = powered ? RailConnectionState.SLIDING_GENERIC : RailConnectionState.LOCKED_FIXED;
        connection.alignment = null;
        persist(level, group, connection, finalProjection.t());
    }

    private boolean switchToFixed(ServerLevel level, RailConnection connection, RailGroup group,
                                  ServerSubLevel cargo, CargoRailBlockEntity interfaceEntity,
                                  Projection projection) {
        PhysicsConstraintHandle previous = connection.handle;
        if (previous != null && previous.isValid()) previous.remove();
        FixedConstraintHandle fixed = createFixedConstraint(level, group, cargo, projection);
        if (fixed != null) {
            connection.handle = fixed;
            connection.state = RailConnectionState.LOCKED_FIXED;
            persist(level, group, connection, projection.t());
            return true;
        }
        Projection rollbackProjection = projectInterface(level, group, interfaceEntity);
        GenericConstraintHandle rollback = withinHoldingRange(group, rollbackProjection)
            ? createSlidingConstraint(level, group, cargo, rollbackProjection) : null;
        connection.handle = rollback;
        connection.state = RailConnectionState.SLIDING_GENERIC;
        return rollback != null;
    }

    private boolean switchToGeneric(ServerLevel level, RailConnection connection, RailGroup group,
                                    ServerSubLevel cargo, CargoRailBlockEntity interfaceEntity,
                                    Projection projection) {
        PhysicsConstraintHandle previous = connection.handle;
        if (previous != null && previous.isValid()) previous.remove();
        GenericConstraintHandle generic = createSlidingConstraint(level, group, cargo, projection);
        if (generic != null) {
            connection.handle = generic;
            connection.state = RailConnectionState.SLIDING_GENERIC;
            persist(level, group, connection, projection.t());
            return true;
        }
        Projection rollbackProjection = projectInterface(level, group, interfaceEntity);
        FixedConstraintHandle rollback = rollbackProjection == null ? null
            : createFixedConstraint(level, group, cargo, rollbackProjection);
        connection.handle = rollback;
        connection.state = RailConnectionState.LOCKED_FIXED;
        return rollback != null;
    }
}
