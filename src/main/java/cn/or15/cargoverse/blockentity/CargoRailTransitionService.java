package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.MAX_LATERAL_HOLD_ERROR;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createSlidingConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.nearestMember;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;

/** Selects and applies transitions between touching rail path groups. */
final class CargoRailTransitionService {
    private final CargoRailTransitionContext context;

    CargoRailTransitionService(CargoRailTransitionContext context) {
        this.context = context;
    }

    boolean switchIfBetter(ServerLevel level, RailConnection connection, RailGroup current,
                           CargoRailBlockEntity interfaceEntity, Projection currentProjection) {
        RailTransition transition = find(level, connection, current, interfaceEntity, currentProjection);
        return transition != null && switchGroup(level, connection, current,
            transition.group(), transition.projection(), currentProjection);
    }

    private RailTransition find(ServerLevel level, RailConnection connection, RailGroup current,
                                CargoRailBlockEntity interfaceEntity, Projection currentProjection) {
        double endpointDistance = Math.min(Math.abs(currentProjection.t() - current.minT),
            Math.abs(current.maxT - currentProjection.t()));
        if (endpointDistance > 1.5D) return null;
        RailTransition best = null;
        Set<RailGroup> candidates = Collections.newSetFromMap(new IdentityHashMap<>());
        for (BlockPos member : current.members) {
            candidates.addAll(this.context.groupsAt(member));
            for (Direction direction : Direction.values()) {
                candidates.addAll(this.context.groupsAt(member.relative(direction)));
            }
        }
        for (RailGroup candidate : candidates) {
            if (candidate == current || !candidate.mainId.equals(connection.mainId)
                || !groupsTouch(current, candidate)) continue;
            Projection projection = projectInterface(level, candidate, interfaceEntity);
            if (projection == null || projection.t() < candidate.minT - 0.05D
                || projection.t() > candidate.maxT + 0.05D
                || projection.lateralDistance() > MAX_LATERAL_HOLD_ERROR
                || projection.lateralDistance() + 0.02D >= currentProjection.lateralDistance()) continue;
            if (best == null || projection.lateralDistance() < best.projection().lateralDistance()) {
                best = new RailTransition(candidate, projection);
            }
        }
        return best;
    }

    private boolean switchGroup(ServerLevel level, RailConnection connection, RailGroup current,
                                RailGroup next, Projection nextProjection, Projection currentProjection) {
        PhysicsConstraintHandle previous = connection.handle;
        if (previous != null && previous.isValid()) previous.remove();
        GenericConstraintHandle nextHandle = createSlidingConstraint(level, next, connection.cargo, nextProjection);
        if (nextHandle != null) {
            UUID previousPath = connection.pathId;
            connection.handle = nextHandle;
            connection.pathId = next.pathId;
            connection.groupController = next.controller;
            connection.railMemberPos = nearestMember(level, next, connection.interfacePos);
            this.context.reindexConnectionPath(connection, previousPath);
            this.context.persistConnection(level, next, connection, nextProjection.t());
            return true;
        }
        GenericConstraintHandle rollback = createSlidingConstraint(level, current, connection.cargo, currentProjection);
        connection.handle = rollback;
        return rollback != null;
    }

    private static boolean groupsTouch(RailGroup first, RailGroup second) {
        for (BlockPos firstMember : first.members) {
            for (BlockPos secondMember : second.members) {
                if (firstMember.distManhattan(secondMember) <= 1) return true;
            }
        }
        return false;
    }
}
