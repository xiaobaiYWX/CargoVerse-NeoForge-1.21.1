package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.CAPTURE_DISTANCE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.CAPTURE_ENDPOINT_RANGE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.INTERFACE_INDEX_CELL_SIZE;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.RECAPTURE_COOLDOWN;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.captureVelocitySafe;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAxisCompatible;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectGlobal;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;

/** Captures eligible cargo interfaces at open rail endpoints. */
final class CargoRailCaptureService {
    private final CargoRailCaptureContext context;
    private final CargoRailInterfaceIndex interfaceIndex;
    private final Map<BlockPos, Cooldown> cooldowns = new HashMap<>();
    private long lastCaptureTick = Long.MIN_VALUE;

    CargoRailCaptureService(CargoRailCaptureContext context, CargoRailInterfaceIndex interfaceIndex) {
        this.context = context;
        this.interfaceIndex = interfaceIndex;
    }

    boolean beginTick(long gameTime) {
        if (this.lastCaptureTick == gameTime) return false;
        this.lastCaptureTick = gameTime;
        return true;
    }

    void addCooldown(BlockPos interfacePos, RailGroupId groupId, long gameTime) {
        this.cooldowns.put(interfacePos.immutable(), new Cooldown(groupId, gameTime + RECAPTURE_COOLDOWN));
    }

    void capture(ServerLevel level, long gameTime) {
        this.context.interfaceSnapshot().forEach((pos, entity) -> {
            if (!isInterface(entity)) this.context.removeInvalidInterface(pos);
        });
        Set<UUID> captured = new HashSet<>();
        int radius = Math.max(1, (int) Math.ceil(CAPTURE_ENDPOINT_RANGE / INTERFACE_INDEX_CELL_SIZE));
        for (RailEndpoint endpoint : this.context.captureEndpoints()) {
            if (!this.context.isOpenCaptureEndpoint(endpoint)) continue;
            Vector3d endpointGlobal = projectGlobal(level, endpoint.group().path.sample(endpoint.t()).point);
            InterfaceCandidate best = null;
            Projection bestProjection = null;
            for (InterfaceCandidate candidate : this.interfaceIndex.nearby(endpointGlobal, radius)) {
                Vector3d offset = new Vector3d(candidate.globalPosition()).sub(endpointGlobal);
                if (Math.abs(offset.x) > CAPTURE_ENDPOINT_RANGE || Math.abs(offset.y) > CAPTURE_ENDPOINT_RANGE
                    || Math.abs(offset.z) > CAPTURE_ENDPOINT_RANGE) continue;
                Cooldown cooldown = liveCooldown(candidate.entity().getBlockPos(), gameTime);
                if (captured.contains(candidate.cargoId()) || candidate.cargoId().equals(endpoint.group().mainId)
                    || cooldown != null && cooldown.groupId().equals(endpoint.group().id())
                    || this.context.connectionAt(candidate.entity().getBlockPos()) != null
                    || this.context.connectionForCargo(candidate.cargoId()) != null) continue;
                Projection projection = projectInterface(level, endpoint.group(), candidate.entity());
                if (projection == null || Math.abs(projection.t() - endpoint.t()) > CAPTURE_ENDPOINT_RANGE
                    || projection.lateralDistance() > CAPTURE_DISTANCE
                    || !interfaceAxisCompatible(level, candidate.entity(), projection)
                    || !captureVelocitySafe(level, endpoint.group(), candidate.cargo(), candidate.entity(), projection)) continue;
                if (bestProjection == null || projection.lateralDistance() < bestProjection.lateralDistance()) {
                    best = candidate;
                    bestProjection = projection;
                }
            }
            if (best == null) continue;
            CargoRailAlignment alignment = CargoRailAlignment.create(endpoint.group(), best.cargo(), best.entity(), bestProjection);
            if (alignment == null) continue;
            this.context.indexCapturedConnection(new RailConnection(best.cargo(), endpoint.group().mainId,
                endpoint.group().pathId, endpoint.group().controller, endpoint.node(),
                best.entity().getBlockPos().immutable(), RailConnectionState.ALIGNING, null, alignment));
            captured.add(best.cargoId());
        }
    }

    private Cooldown liveCooldown(BlockPos pos, long gameTime) {
        Cooldown cooldown = this.cooldowns.get(pos);
        if (cooldown != null && cooldown.untilTick() <= gameTime) {
            this.cooldowns.remove(pos, cooldown);
            return null;
        }
        return cooldown;
    }
}
