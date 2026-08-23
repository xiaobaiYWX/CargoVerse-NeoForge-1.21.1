package cn.or15.cargoverse.trademap;

import cn.or15.cargoverse.block.NavigationMarkBlock;
import cn.or15.cargoverse.block.TradeMapTableBlock;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Isolated server-world coverage for the trade-map feature blocks. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class TradeMapGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos NAVIGATION_MARK = new BlockPos(2, 2, 2);
    private static final BlockPos TABLE_ORIGIN = new BlockPos(5, 2, 5);

    private TradeMapGameTests() {
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20,
              batch = "trade_map_navigation_access")
    public static void claimedNavigationMarkRetainsItsOwner(GameTestHelper helper) {
        BlockState state = ModBlocks.NAVIGATION_MARK.get().defaultBlockState()
            .setValue(NavigationMarkBlock.PART, NavigationMarkBlock.Part.MAIN);
        helper.setBlock(NAVIGATION_MARK, state);
        NavigationMarkBlockEntity beacon = helper.getBlockEntity(NAVIGATION_MARK);
        UUID owner = UUID.fromString("66996185-f85f-4a22-a9f6-6ea5dd86d7a7");
        UUID visitor = UUID.fromString("dcd9b407-306f-4688-990a-cf5ef10f15d8");
        beacon.updateNavigationSettings("North Gate", false, owner);

        helper.assertTrue(beacon.mayEdit(owner),
            "Navigation-mark owner lost edit access");
        helper.assertTrue(!beacon.mayEdit(visitor),
            "A visitor gained edit access to a claimed navigation mark");
        beacon.updateNavigationSettings("North Gate", false, visitor);
        helper.assertTrue(owner.equals(beacon.navigationOwner()),
            "Supplying another owner replaced an existing navigation owner");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 20,
              batch = "trade_map_table_cache")
    public static void tableCacheInvalidatesAcrossMemberRemoval(GameTestHelper helper) {
        BlockState state = ModBlocks.TRADE_MAP_TABLE.get().defaultBlockState()
            .setValue(TradeMapTableBlock.FACING, Direction.UP);
        for (int z = 0; z < 2; z++) {
            for (int x = 0; x < 2; x++) {
                helper.setBlock(TABLE_ORIGIN.offset(x, 0, z), state);
            }
        }
        TradeMapTableBlockEntity controller = helper.getBlockEntity(TABLE_ORIGIN);
        TradeMapTableBlockEntity other = helper.getBlockEntity(
            TABLE_ORIGIN.offset(1, 0, 1));
        helper.assertTrue(controller.resolveStructure().isPresent(),
            "Complete 2x2 chart table did not resolve");
        helper.assertTrue(other.resolveStructure().isPresent(),
            "Resolved chart-table component was not shared with its members");

        helper.destroyBlock(TABLE_ORIGIN.offset(1, 0, 1));
        helper.assertTrue(controller.resolveStructure().isEmpty(),
            "Removing a chart-table member left the shared cache valid");

        helper.setBlock(TABLE_ORIGIN.offset(1, 0, 1), state);
        helper.assertTrue(controller.resolveStructure().isPresent(),
            "Replacing a chart-table member did not invalidate the failed cache");
        helper.succeed();
    }
}
