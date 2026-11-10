package cn.or15.cargoverse.worldui.preview;

import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot.PreviewBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry-backed shape tests; deliberately independent of client models or a graphics context. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class PreviewGeometryGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 10)
    public static void solidPreviewKeepsOnlyItsOuterBoundary(GameTestHelper helper) {
        var access = new PreviewBlockAccess(16);
        var stone = Blocks.STONE.defaultBlockState();
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            add(access, new BlockPos(x, y, z), stone);
        }
        int visible = 0;
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            var pos = new BlockPos(x, y, z);
            for (Direction face : Direction.values()) if (access.visible(stone, pos, face)) visible++;
        }
        helper.assertTrue(visible == 6 * 16 * 16, "Preview internal faces were retained or exterior faces disappeared: " + visible);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 10)
    public static void glassAndPartialBlocksUseTheirRealOcclusionRules(GameTestHelper helper) {
        var access = new PreviewBlockAccess(3);
        var pos = BlockPos.ZERO;
        var stone = Blocks.STONE.defaultBlockState();
        add(access, pos, stone);
        add(access, pos.east(), Blocks.GLASS.defaultBlockState());
        helper.assertTrue(access.visible(stone, pos, Direction.EAST), "Glass incorrectly removed the solid face behind it");
        add(access, pos.east(), Blocks.STONE_SLAB.defaultBlockState());
        helper.assertTrue(access.visible(stone, pos, Direction.EAST), "Half slab incorrectly removed the whole neighboring face");
        add(access, pos.east(), stone);
        helper.assertTrue(!access.visible(stone, pos, Direction.EAST), "Solid adjoining face was not culled");
        var glass = Blocks.GLASS.defaultBlockState();
        add(access, pos, glass); add(access, pos.east(), glass);
        helper.assertTrue(!access.visible(glass, pos, Direction.EAST), "Identical glass did not use skipRendering");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 10)
    public static void packedPositionHeightDoesNotWrapTheTopOntoTheBottom(GameTestHelper helper) {
        var access = new PreviewBlockAccess(4096);
        var stone = Blocks.STONE.defaultBlockState();
        add(access, BlockPos.ZERO, stone);
        var top = new BlockPos(0, 4095, 0);
        add(access, top, stone);
        helper.assertTrue(access.visible(stone, top, Direction.UP), "Top neighbor wrapped to the preview bottom");
        helper.assertTrue(access.visible(stone, BlockPos.ZERO, Direction.DOWN), "Bottom neighbor wrapped to the preview top");
        helper.succeed();
    }

    private static void add(PreviewBlockAccess access, BlockPos pos, BlockState state) {
        access.add(new PreviewBlock(pos.getX(), pos.getY(), pos.getZ(), Block.getId(state)));
    }

    private PreviewGeometryGameTests() {}
}
