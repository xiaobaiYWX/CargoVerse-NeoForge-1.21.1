package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Minimal geometry contract for the isolated heavy docking subsystem. */
interface DockingEndpoint {
    BlockPos dockingBlockPos();

    Direction dockingFacing();

    Direction bearingAxis();

    Vec3 dockingSurfacePosition();

    SubLevel dockingSubLevel();
}
