package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;

import java.util.UUID;

record InterfaceCandidate(CargoRailBlockEntity entity, ServerSubLevel cargo, UUID cargoId,
                          Vector3d globalPosition) {
}
