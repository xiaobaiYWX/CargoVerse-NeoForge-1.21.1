package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3d;

import java.util.List;
import java.util.UUID;

import static cn.or15.cargoverse.blockentity.CargoRailConstants.STATIC_WORLD_ID;

/** Immutable materialized rail path used by capture and motion components. */
final class RailGroup {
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
              Vector3d originLocal, double minT, double maxT, List<BlockPos> members,
              BlockPos controller, CargoRailPathGeometry path) {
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
