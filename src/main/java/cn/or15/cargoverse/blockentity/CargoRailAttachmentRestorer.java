package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.RESTORE_BUDGET_PER_TICK;
import static cn.or15.cargoverse.blockentity.CargoRailConstants.RESTORE_MAX_BACKOFF;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createFixedConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.createSlidingConstraint;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.interfaceAxisCompatible;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.isInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.projectInterface;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.subLevel;
import static cn.or15.cargoverse.blockentity.CargoRailPhysics.withinHoldingRange;

/** Budgeted restoration of persisted interface-to-rail attachments. */
final class CargoRailAttachmentRestorer {
    private final CargoRailAttachmentRestoreContext context;
    private final CargoRailRestoreQueue<CargoRailAttachmentSavedData.Attachment> queue = new CargoRailRestoreQueue<>();
    private boolean initialized;
    private long lastProcessTick = Long.MIN_VALUE;

    CargoRailAttachmentRestorer(CargoRailAttachmentRestoreContext context) {
        this.context = context;
    }

    void process(ServerLevel level, long gameTime) {
        initialize(level, gameTime);
        if (this.lastProcessTick == gameTime) return;
        this.lastProcessTick = gameTime;
        int budget = RESTORE_BUDGET_PER_TICK;
        while (budget-- > 0) {
            Map.Entry<BlockPos, CargoRailRestoreQueue.Entry<CargoRailAttachmentSavedData.Attachment>> queued =
                this.queue.pollDue(gameTime);
            if (queued == null) break;
            CargoRailRestoreQueue.Entry<CargoRailAttachmentSavedData.Attachment> pending = queued.getValue();
            RestoreResult result = restoreOne(level, pending.value);
            if (result == RestoreResult.SUCCESS) {
                this.queue.remove(queued.getKey(), pending);
            } else if (result == RestoreResult.DROP) {
                this.queue.remove(queued.getKey(), pending);
                CargoRailAttachmentSavedData.get(level).removeInterface(pending.value.interfacePos());
            } else {
                this.queue.retry(queued.getKey(), pending, gameTime, RESTORE_MAX_BACKOFF);
            }
        }
    }

    void expedite(BlockPos interfacePos) { this.queue.expedite(interfacePos); }
    void expediteAll() { this.queue.expediteAll(); }
    void remove(BlockPos interfacePos) { this.queue.remove(interfacePos); }
    void enqueue(BlockPos interfacePos, CargoRailAttachmentSavedData.Attachment attachment, long tick) {
        this.queue.enqueue(interfacePos, attachment, tick);
    }

    private void initialize(ServerLevel level, long gameTime) {
        if (this.initialized) return;
        for (CargoRailAttachmentSavedData.Attachment attachment : CargoRailAttachmentSavedData.get(level).all()) {
            if (this.context.connectionAt(attachment.interfacePos()) == null) {
                this.queue.enqueue(attachment.interfacePos(), attachment, gameTime);
            }
        }
        this.initialized = true;
    }

    private RestoreResult restoreOne(ServerLevel level, CargoRailAttachmentSavedData.Attachment attachment) {
        if (this.context.connectionAt(attachment.interfacePos()) != null) return RestoreResult.SUCCESS;
        RailGroup group = this.context.groupForPath(attachment.pathId());
        CargoRailBlockEntity interfaceEntity = this.context.interfaceAt(attachment.interfacePos());
        if (group == null || !isInterface(interfaceEntity)) return RestoreResult.RETRY;
        if (group.axis != attachment.axis() || !group.mainId.equals(attachment.mainId())) return RestoreResult.DROP;
        if (!(subLevel(interfaceEntity) instanceof ServerSubLevel cargo) || cargo.getUniqueId() == null) return RestoreResult.RETRY;
        if (!cargo.getUniqueId().equals(attachment.cargoId())) return RestoreResult.DROP;
        RailConnection occupied = this.context.connectionForCargo(cargo.getUniqueId());
        if (occupied != null) return occupied.interfacePos.equals(attachment.interfacePos()) ? RestoreResult.SUCCESS : RestoreResult.RETRY;
        Projection projection = projectInterface(level, group, interfaceEntity);
        if (!withinHoldingRange(group, projection) || !interfaceAxisCompatible(level, interfaceEntity, projection)) return RestoreResult.RETRY;
        boolean powered = this.context.isGroupPowered(group);
        PhysicsConstraintHandle handle = powered ? createSlidingConstraint(level, group, cargo, projection)
            : createFixedConstraint(level, group, cargo, projection);
        if (handle == null) return RestoreResult.RETRY;
        RailConnection connection = new RailConnection(cargo, group.mainId, group.pathId, group.controller,
            attachment.railPos().immutable(), attachment.interfacePos().immutable(),
            powered ? RailConnectionState.SLIDING_GENERIC : RailConnectionState.LOCKED_FIXED, handle, null);
        this.context.indexRestoredConnection(connection);
        this.context.persist(level, group, connection, projection.t());
        return RestoreResult.SUCCESS;
    }
}
