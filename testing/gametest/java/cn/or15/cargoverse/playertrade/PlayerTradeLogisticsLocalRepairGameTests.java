package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics_budget")
@PrefixGameTestTemplate(false)
public final class PlayerTradeLogisticsLocalRepairGameTests {
    private static int previous;
    private static void before(ServerLevel level) {
        cleanup(level);
        previous = CargoVerseConfig.playerTradeLogisticsWorkPerTick.get(); CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(32);
    }
    private static void cleanup(ServerLevel level) {
        for (var entry : PlayerTradePointSavedData.get(level).entries()) {
            if (PlayerTradeLogisticsEndpoints.loaded(level, entry.pos())
                && level.getBlockEntity(entry.pos()) instanceof PlayerTradePointBlockEntity core && entry.id().equals(core.tradePointId())) core.pauseTrading();
        }
    }
    private static void after(ServerLevel level) { cleanup(level); CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(previous); }
    @BeforeBatch(batch="logistics_local_tree") public static void beforeTree(ServerLevel level) { before(level); }
    @AfterBatch(batch="logistics_local_tree") public static void afterTree(ServerLevel level) { after(level); }
    @BeforeBatch(batch="logistics_local_loop") public static void beforeLoop(ServerLevel level) { before(level); }
    @AfterBatch(batch="logistics_local_loop") public static void afterLoop(ServerLevel level) { after(level); }
    @BeforeBatch(batch="logistics_local_limit") public static void beforeLimit(ServerLevel level) { before(level); }
    @AfterBatch(batch="logistics_local_limit") public static void afterLimit(ServerLevel level) { after(level); }
    @BeforeBatch(batch="logistics_local_single_anchor_loop") public static void beforeSingleAnchor(ServerLevel level) { before(level); }
    @AfterBatch(batch="logistics_local_single_anchor_loop") public static void afterSingleAnchor(ServerLevel level) { after(level); }
    private record Setup(PlayerTradePointBlockEntity core, PlayerTradeVaultReceiverBlockEntity a,
                         PlayerTradeVaultReceiverBlockEntity b, ItemVaultBlockEntity vault) {}
    private static void pipe(GameTestHelper helper, int x, int z) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
    }
    private static PlayerTradeVaultReceiverBlockEntity receiver(GameTestHelper helper, int x, int z, Direction facing) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(x, 1, z));
        level.setBlock(pos.relative(facing.getOpposite()), AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState().setValue(PlayerTradeVaultReceiverBlock.FACING, facing), Block.UPDATE_ALL);
        return (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(pos);
    }
    private static Setup setup(GameTestHelper helper) {
        var level = helper.getLevel(); var root = helper.absolutePos(new BlockPos(2, 1, 2)); var block = ModBlocks.PLAYER_TRADE_POINT.get();
        level.setBlock(root, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, root, block.defaultBlockState(), null, ItemStack.EMPTY);
        var core = (PlayerTradePointBlockEntity)level.getBlockEntity(root); core.setOwner(UUID.randomUUID(), "LocalOwner");
        for (int x = 3; x <= 20; x++) pipe(helper, x, 3);
        for (int z = 4; z <= 11; z++) pipe(helper, 8, z);
        var a = receiver(helper, 21, 3, Direction.WEST); var b = receiver(helper, 8, 12, Direction.NORTH);
        var vault = (ItemVaultBlockEntity)level.getBlockEntity(b.storagePosition()); vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 12));
        helper.assertTrue(core.enableTrading(), "Activation rejected"); return new Setup(core, a, b, vault);
    }
    private static void settled(GameTestHelper helper, Setup setup, Runnable action) { settled(helper, setup, action, 0); }
    private static void settled(GameTestHelper helper, Setup setup, Runnable action, int quiet) {
        helper.runAfterDelay(1, () -> {
            var network = PlayerTradeLogisticsNetwork.get(helper.getLevel()); network.tick(helper.getLevel());
            var data = network.diagnostics(helper.getLevel());
            helper.assertTrue(data.serverTickWork() <= 32, "Local repair bypassed the server budget");
            // Another batch may have legitimately unloaded a different core. That
            // network must not prevent this terminal's own stable route being tested.
            boolean idle = !network.ownershipUnconfirmed(setup.core.tradePointId());
            if (idle && quiet >= 1) action.run(); else settled(helper, setup, action, idle ? quiet + 1 : 0);
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=180, batch="logistics_local_tree")
    public static void cutsExtensionsAndTerminalChangesUseLocalSearchAndRetainTheOtherBranch(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        settled(helper, setup, () -> {
            var before = network.diagnostics(level); var cut = helper.absolutePos(new BlockPos(8, 1, 7));
            level.removeBlock(cut, false);
            helper.assertTrue(network.connected(level, setup.core.tradePointId(), setup.a.getBlockPos())
                && !network.connected(level, setup.core.tradePointId(), setup.b.getBlockPos()), "Cut paused a certified other branch or retained the severed route");
            network.tick(level);
            helper.assertTrue(network.connected(level, setup.core.tradePointId(), setup.a.getBlockPos()), "Partial processing disabled the safe branch");
            settled(helper, setup, () -> {
                var afterCut = network.diagnostics(level);
                helper.assertTrue(afterCut.localCompletions() > before.localCompletions()
                    && afterCut.localFallbacks() == before.localFallbacks() && afterCut.fullSearches() == before.fullSearches(),
                    "Simple cut did not use local repair: " + afterCut);
                helper.assertTrue(setup.b.tradePointId() == null && setup.a.tradePointId().equals(setup.core.tradePointId())
                    && setup.vault.getInventoryOfBlock().getStackInSlot(0).getCount() == 12, "Local cut lost ownership isolation or contents");
                pipe(helper, 12, 4);
                settled(helper, setup, () -> {
                    helper.assertTrue(network.ownerAt(helper.absolutePos(new BlockPos(12, 1, 4))).equals(setup.core.tradePointId()), "Leaf extension not claimed");
                    var extra = receiver(helper, 12, 5, Direction.NORTH);
                    settled(helper, setup, () -> {
                        helper.assertTrue(extra.tradePointId().equals(setup.core.tradePointId()), "New endpoint did not locally bind");
                        level.removeBlock(extra.getBlockPos(), false);
                        settled(helper, setup, () -> {
                            helper.assertTrue(!setup.core.hasComponentAddress(PlayerTradePointComponentType.VAULT_RECEIVER, extra.getBlockPos()), "Removed endpoint retained an address");
                            pipe(helper, 8, 7);
                            settled(helper, setup, () -> {
                                var result = network.diagnostics(level);
                                helper.assertTrue(setup.b.tradePointId().equals(setup.core.tradePointId()) && result.localFallbacks() == before.localFallbacks()
                                    && result.localCompletions() >= before.localCompletions() + 5 && result.fullSearches() == before.fullSearches(),
                                    "Local repair/reconnection fell back or failed: " + result);
                                System.out.println("LOGISTICS LOCAL MEASUREMENT " + result); helper.succeed();
                            });
                        });
                    });
                });
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=160, batch="logistics_local_loop")
    public static void loopsAndAlternativeRoutesAlwaysFallBackWithoutDeletingReachableEndpoints(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        settled(helper, setup, () -> {
            var before = network.diagnostics(level);
            for (int z = 4; z <= 8; z++) pipe(helper, 10, z);
            pipe(helper, 9, 8);
            settled(helper, setup, () -> {
                helper.assertTrue(network.diagnostics(level).localFallbacks() > before.localFallbacks(), "New multi-anchor route did not force full verification");
                var loop = network.diagnostics(level);
                level.removeBlock(helper.absolutePos(new BlockPos(8, 1, 7)), false);
                helper.assertTrue(network.connected(level, setup.core.tradePointId(), setup.a.getBlockPos()), "Unchanged trunk lost its path witness");
                settled(helper, setup, () -> {
                    var result = network.diagnostics(level);
                    helper.assertTrue(setup.b.tradePointId().equals(setup.core.tradePointId())
                        && network.connected(level, setup.core.tradePointId(), setup.b.getBlockPos())
                        && network.distance(level, setup.core.tradePointId(), helper.absolutePos(new BlockPos(8, 1, 8))) > 11,
                        "BFS descendants were deleted despite a valid alternate route");
                    helper.assertTrue(result.localFallbacks() > loop.localFallbacks() && result.localCompletions() == loop.localCompletions(),
                        "Cyclic network bypassed full verification");
                    helper.assertTrue(setup.vault.getInventoryOfBlock().getStackInSlot(0).getCount() == 12, "Reroute changed native contents"); helper.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=180, batch="logistics_local_limit")
    public static void oversizedBranchesFallBackButNeverPauseAnUntouchedTrunk(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        for (int x = 8; x <= 20; x++) pipe(helper, x, 5);
        for (int x = 10; x <= 20; x += 2) for (int z = 6; z <= 15; z++) pipe(helper, x, z);
        var far = receiver(helper, 20, 16, Direction.NORTH);
        settled(helper, setup, () -> {
            var before = network.diagnostics(level);
            helper.assertTrue(setup.core.tradePointId().equals(far.tradePointId()), "Large-tree fixture did not connect its far receiver");
            level.removeBlock(helper.absolutePos(new BlockPos(9, 1, 5)), false);
            helper.assertTrue(network.connected(level, setup.core.tradePointId(), setup.a.getBlockPos()), "Trunk lost its unaffected witness before fallback");
            settled(helper, setup, () -> {
                helper.assertTrue(far.tradePointId() == null && network.connected(level, setup.core.tradePointId(), setup.a.getBlockPos())
                    && network.diagnostics(level).localFallbacks() > before.localFallbacks(), "Large cut did not fall back safely");
                helper.succeed();
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=150, batch="logistics_local_single_anchor_loop")
    public static void twoReturnsToTheSameAnchorAreStillALoop(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        settled(helper, setup, () -> {
            var before = network.diagnostics(level);
            for (int z = 11; z <= 14; z++) { pipe(helper, 7, z); pipe(helper, 9, z); }
            pipe(helper, 8, 14);
            settled(helper, setup, () -> {
                var result = network.diagnostics(level);
                helper.assertTrue(result.localFallbacks() > before.localFallbacks() && result.localCompletions() == before.localCompletions()
                    && setup.core.tradePointId().equals(setup.b.tradePointId()), "Two attachment edges to one old node were incorrectly accepted as a leaf");
                helper.succeed();
            });
        });
    }
    private PlayerTradeLogisticsLocalRepairGameTests() {}
}
