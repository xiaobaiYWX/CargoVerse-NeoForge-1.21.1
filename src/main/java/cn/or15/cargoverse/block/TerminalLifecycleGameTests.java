package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.worldui.WorldUiController;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Whole-terminal removal and externally damaged controller lifetime contracts. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class TerminalLifecycleGameTests {
    private TerminalLifecycleGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 20,
        batch = "terminal_controller_lifetime")
    public static void placeholdersDoNotOwnLifetimeButNormalRemovalStillDismantles(
        GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(4, 1, 4));
        List<Block> terminals = List.of(ModBlocks.CONTAINER_LOADER.get(),
            ModBlocks.CARGO_UNLOADER.get(), ModBlocks.CARGO_MANUFACTURING_PLATFORM.get(),
            ModBlocks.ITEM_VENDING_MACHINE.get(),
            ModBlocks.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get(),
            ModBlocks.TRADE_POINT_INFORMATION_CABINET.get(),
            ModBlocks.WAREHOUSE_INPUT_INFORMATION_CABINET.get(),
            ModBlocks.WAREHOUSE_OUTPUT_INFORMATION_CABINET.get(),
            ModBlocks.PLAYER_CONTAINER_LOADER.get(), ModBlocks.PLAYER_CARGO_UNLOADER.get(),
            ModBlocks.PLAYER_TRADE_POINT.get(), ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get(),
            ModBlocks.PLAYER_TRADE_BEACON.get(),
            ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        for (Block block : terminals) {
            place(level, origin, block);
            var controller = (WorldUiController) level.getBlockEntity(origin);
            helper.assertTrue(controller != null && controller.isWorldUiStructureValid(),
                "Placed controller was not valid: " + block);
            List<BlockPos> parts = BlockPos.betweenClosedStream(origin.offset(-3, 0, -3),
                origin.offset(3, 3, 3)).filter(pos -> level.getBlockState(pos).is(block))
                .filter(pos -> !pos.equals(origin)).map(BlockPos::immutable).toList();
            helper.assertTrue(!parts.isEmpty(), "Terminal did not place placeholders: " + block);

            // Deliberately bypass onRemove, as bulk world editors can do.
            BlockPos missingPart = parts.getFirst();
            BlockState partState = level.getBlockState(missingPart);
            replaceWithoutCallbacks(level, missingPart, Blocks.AIR.defaultBlockState());
            helper.assertTrue(controller.isWorldUiStructureValid(),
                "Missing placeholder invalidated surviving controller: " + block);
            BlockState root = level.getBlockState(origin);
            replaceWithoutCallbacks(level, origin, Blocks.AIR.defaultBlockState());
            helper.assertTrue(!controller.isWorldUiStructureValid(),
                "Stale block entity kept a removed controller valid: " + block);
            replaceWithoutCallbacks(level, origin, root);
            replaceWithoutCallbacks(level, missingPart, partState);

            level.setBlock(missingPart, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(level.getBlockState(origin).isAir()
                && level.getBlockEntity(origin) == null,
                "Normal placeholder removal failed to dismantle controller: " + block);
            helper.assertTrue(level.getBlockState(missingPart).is(Blocks.STONE),
                "Cleanup removed the replacement block: " + block);
            helper.assertTrue(parts.stream().filter(pos -> !pos.equals(missingPart))
                .noneMatch(pos -> level.getBlockState(pos).is(block)),
                "Normal dismantling left terminal placeholders: " + block);
            level.removeBlock(missingPart, false);

            place(level, origin, block);
            level.setBlock(origin, partState, Block.UPDATE_ALL);
            helper.assertTrue(level.getBlockEntity(origin) == null
                && level.getBlockState(origin).equals(partState),
                "Changing controller to a placeholder retained its entity or lost replacement: " + block);
            helper.assertTrue(parts.stream().noneMatch(pos -> level.getBlockState(pos).is(block)),
                "Changing controller role failed to clear the terminal: " + block);
            level.removeBlock(origin, false);
        }
        helper.succeed();
    }

    private static void place(ServerLevel level, BlockPos pos, Block block) {
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    private static void replaceWithoutCallbacks(ServerLevel level, BlockPos pos,
                                                BlockState state) {
        var chunk = level.getChunkAt(pos);
        chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(
            pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        chunk.setUnsaved(true);
    }
}
