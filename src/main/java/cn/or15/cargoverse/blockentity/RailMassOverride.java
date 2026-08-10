package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Matrix3d;

/** Temporary mass state owned by a rail connection. */
final class RailMassOverride {
    ServerSubLevel body;
    boolean applied;
    double appliedMass;
    Matrix3d appliedInertiaTensor;

    RailMassOverride(ServerSubLevel body) {
        this.body = body;
    }
}
