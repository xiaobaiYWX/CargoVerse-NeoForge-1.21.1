package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Two block IDs, one controller and the same lifetime contract as ordinary terminals. */
public final class HeavyDockingAssembly {
    private HeavyDockingAssembly() {}

    public static BlockPos partPosition(BlockPos controller, BlockState state) {
        return controller.relative(RotaryDockingConnectorBlock.modelRight(state));
    }

    public static BlockPos controllerPosition(BlockPos part, BlockState state) {
        return part.relative(HeavyDockingOrientation.modelRight(
            state.getValue(HeavyDockingInterfacePartBlock.FACING),
            state.getValue(HeavyDockingInterfacePartBlock.MOUNT_FACE)).getOpposite());
    }

    public static BlockState partState(BlockState controller) {
        return ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get().defaultBlockState()
            .setValue(HeavyDockingInterfacePartBlock.FACING,
                controller.getValue(RotaryDockingConnectorBlock.FACING))
            .setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE,
                controller.getValue(RotaryDockingConnectorBlock.MOUNT_FACE));
    }

    public static boolean matchesController(BlockState controller, BlockState part) {
        return controller.is(ModBlocks.HEAVY_DOCKING_INTERFACE.get())
            && part.is(ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get())
            && part.equals(partState(controller));
    }

    public static boolean hasController(BlockGetter level, BlockPos pos, BlockState expected) {
        return expected.is(ModBlocks.HEAVY_DOCKING_INTERFACE.get())
            && level.getBlockState(pos).equals(expected);
    }

    public static boolean available(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
            && level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public static boolean placePart(Level level, BlockPos pos, BlockState controller) {
        if (level.isClientSide || !hasController(level, pos, controller)) return false;
        BlockPos partPos = partPosition(pos, controller);
        if (!available(level, partPos)) return false;
        BlockState expected = partState(controller);
        BlockState current = level.getBlockState(partPos);
        if (current.equals(expected)) return true;
        return current.canBeReplaced() && level.setBlock(partPos, expected, Block.UPDATE_ALL);
    }

    public static void remove(Level level, BlockPos controllerPos, BlockState controller,
                              BlockPos changedPos) {
        TerminalControllerLifecycle.removeMembers(level, controllerPos, changedPos,
            List.of(new TerminalControllerLifecycle.Member(controllerPos, controller),
                new TerminalControllerLifecycle.Member(partPosition(controllerPos, controller),
                    partState(controller))), () -> {});
    }
}
