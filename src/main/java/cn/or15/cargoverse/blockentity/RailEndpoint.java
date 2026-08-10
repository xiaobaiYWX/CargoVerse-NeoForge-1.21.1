package cn.or15.cargoverse.blockentity;

import net.minecraft.core.BlockPos;

/** A capture point exists only at a path end whose node has one connected path. */
record RailEndpoint(RailGroup group, BlockPos node, double t) {
}
