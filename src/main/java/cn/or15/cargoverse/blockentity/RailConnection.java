package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Mutable lifecycle state for one captured cargo interface. */
final class RailConnection {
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

    RailConnection(ServerSubLevel cargo, UUID mainId, UUID pathId, BlockPos groupController,
                   BlockPos railMemberPos, BlockPos interfacePos, RailConnectionState state,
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
