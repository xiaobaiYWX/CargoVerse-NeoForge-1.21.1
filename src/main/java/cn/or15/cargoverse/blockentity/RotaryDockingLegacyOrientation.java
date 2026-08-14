package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.HeavyConnectionPointBlock;
import cn.or15.cargoverse.block.HeavyDockingInterfacePartBlock;
import cn.or15.cargoverse.block.HeavyDockingOrientation;
import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Migrates pre-mount-face block states to a valid perpendicular local frame. */
final class RotaryDockingLegacyOrientation {
    private RotaryDockingLegacyOrientation() {
    }

    static void repair(RotaryDockingConnectorBlockEntity connector, ServerLevel level) {
        BlockState state = connector.getBlockState();
        Direction facing = state.getValue(RotaryDockingConnectorBlock.FACING);
        Direction storedUp = state.getValue(RotaryDockingConnectorBlock.MOUNT_FACE);
        Direction resolvedUp = HeavyDockingOrientation.resolvedUp(facing, storedUp);
        if (resolvedUp == storedUp) return;
        level.setBlock(connector.getBlockPos(),
            state.setValue(RotaryDockingConnectorBlock.MOUNT_FACE, resolvedUp), Block.UPDATE_CLIENTS);
        var partPos = connector.getBlockPos().relative(facing);
        BlockState part = level.getBlockState(partPos);
        if (part.is(ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get())
            && part.getValue(HeavyDockingInterfacePartBlock.FACING) == facing) {
            level.setBlock(partPos,
                part.setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE, resolvedUp),
                Block.UPDATE_CLIENTS);
        }
    }

    static void repair(HeavyConnectionPointBlockEntity point, ServerLevel level) {
        BlockState state = point.getBlockState();
        Direction facing = state.getValue(HeavyConnectionPointBlock.FACING);
        Direction storedUp = state.getValue(HeavyConnectionPointBlock.MOUNT_FACE);
        Direction resolvedUp = HeavyDockingOrientation.resolvedUp(facing, storedUp);
        if (resolvedUp != storedUp) {
            level.setBlock(point.getBlockPos(),
                state.setValue(HeavyConnectionPointBlock.MOUNT_FACE, resolvedUp),
                Block.UPDATE_CLIENTS);
        }
    }
}
