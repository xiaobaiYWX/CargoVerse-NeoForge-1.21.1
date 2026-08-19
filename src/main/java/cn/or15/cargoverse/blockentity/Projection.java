package cn.or15.cargoverse.blockentity;

import net.minecraft.core.Direction;
import org.joml.Vector3d;

record Projection(double t, double lateralDistance, Vector3d globalOrigin, Vector3d globalAxis,
                  Vector3d interfaceLocal, Vector3d interfaceGlobal, Vector3d closestGlobal,
                  Vector3d railAnchorLocal, Vector3d axisLocal, Vector3d normalLocal,
                  Direction interfaceFacing, Direction.Axis interfaceAxis,
                  double interfaceAxisSign) {
}
