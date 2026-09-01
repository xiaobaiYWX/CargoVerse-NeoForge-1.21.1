package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/** Implemented by a physical panel block that belongs to a World UI controller. */
public interface WorldUiPart {
    Optional<BlockPos> resolveWorldUiController(ServerLevel level,
                                                BlockPos partPos,
                                                BlockState partState);
}
