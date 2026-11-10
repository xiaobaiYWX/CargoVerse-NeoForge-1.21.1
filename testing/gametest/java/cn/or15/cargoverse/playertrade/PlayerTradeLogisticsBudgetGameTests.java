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
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics_budget")
@PrefixGameTestTemplate(false)
public final class PlayerTradeLogisticsBudgetGameTests {
    private static int previous;
    @BeforeBatch(batch="logistics_budget") public static void before(ServerLevel level) {
        PlayerTradeLogisticsTestFixture.pauseExistingNetworks(level);
        previous = CargoVerseConfig.playerTradeLogisticsWorkPerTick.get();
        CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(64);
    }
    @AfterBatch(batch="logistics_budget") public static void after(ServerLevel level) {
        PlayerTradeLogisticsTestFixture.pauseExistingNetworks(level);
        CargoVerseConfig.playerTradeLogisticsWorkPerTick.set(previous);
    }
    private record Setup(PlayerTradePointBlockEntity core, PlayerTradeVaultReceiverBlockEntity receiver, ItemVaultBlockEntity vault) {}
    private static Setup setup(GameTestHelper helper, int x) {
        var level = helper.getLevel(); var root = helper.absolutePos(new BlockPos(x, 1, 2));
        var block = ModBlocks.PLAYER_TRADE_POINT.get(); var state = block.defaultBlockState();
        level.setBlock(root, state, Block.UPDATE_ALL); block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var core = (PlayerTradePointBlockEntity)level.getBlockEntity(root);
        helper.assertTrue(core.setOwner(UUID.randomUUID(), "BudgetOwner"), "Owner registration failed");
        var tank = helper.absolutePos(new BlockPos(x + 4, 1, 6));
        level.setBlock(tank, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(tank.north(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        for (int i = x + 1; i <= x + 4; i++) pipe(helper, i, 3);
        pipe(helper, x + 4, 4);
        helper.assertTrue(core.enableTrading(), "Activation request rejected");
        return new Setup(core, (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(tank.north()),
            (ItemVaultBlockEntity)level.getBlockEntity(tank));
    }
    private static void pipe(GameTestHelper helper, int x, int z) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)),
            ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
    }
    private static void settled(GameTestHelper helper, Setup first, Setup second, Runnable action) {
        helper.runAfterDelay(1, () -> {
            var network = PlayerTradeLogisticsNetwork.get(helper.getLevel());
            network.tick(helper.getLevel());
            var data = network.diagnostics(helper.getLevel());
            helper.assertTrue(data.serverTickWork() <= 64 && data.serverTickBudget() == 64, "Shared server allowance exceeded");
            helper.assertTrue(helper.getTick() < 230, "Logistics fixture did not settle: " + data);
            // Other batches can leave unloaded networks legitimately paused; only
            // these two fixtures must finish rebuilding before the next assertion.
            if (!network.ownershipUnconfirmed(first.core.tradePointId())
                && !network.ownershipUnconfirmed(second.core.tradePointId())
                && data.pendingVisuals() == 0) action.run();
            else settled(helper, first, second, action);
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=240, batch="logistics_budget")
    public static void lowBudgetCoalescesIsolatesIndexesDiscardsStaleDraftsAndEventuallyRecovers(GameTestHelper helper) {
        var level = helper.getLevel(); var first = setup(helper, 2); var second = setup(helper, 18);
        var network = PlayerTradeLogisticsNetwork.get(level);
        settled(helper, first, second, () -> {
            helper.assertTrue(first.core.vaultAvailable() && second.core.vaultAvailable(), "Initial routes did not become usable");
            first.vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 12));
            var cut = helper.absolutePos(new BlockPos(6, 1, 3));
            var before = network.diagnostics(level);
            for (int i = 0; i < 100; i++) network.changed(level, helper.absolutePos(new BlockPos(14, 1, 0)));
            helper.assertTrue(first.core.vaultAvailable() && second.core.vaultAvailable(), "Unrelated changes paused a route");
            for (int i = 0; i < 100; i++) network.changed(level, i % 2 == 0 ? cut : cut.north());
            helper.assertTrue(!first.core.vaultAvailable() && second.core.vaultAvailable(), "Invalidation was not immediate or spread to another core");
            helper.assertTrue(network.diagnostics(level).rebuildsStarted() == before.rebuildsStarted(), "Events synchronously rebuilt a graph");
            settled(helper, first, second, () -> {
                var coalesced = network.diagnostics(level);
                helper.assertTrue(coalesced.rebuildsCompleted() == before.rebuildsCompleted() + 1
                    && coalesced.networkIndexUpdates() == before.networkIndexUpdates() + 1,
                    "Neighbor events were not merged, or unrelated network indexes were rewritten");
                helper.assertTrue(coalesced.mergedEvents() >= before.mergedEvents() + 99
                    && coalesced.ignoredEvents() >= before.ignoredEvents() + 100, "Missing event diagnostics");
                for (int z = 4; z <= 7; z++) pipe(helper, 3, z);
                for (int x = 3; x <= 16; x++) for (int z = 8; z <= 21; z++) pipe(helper, x, z);
                helper.runAfterDelay(4, () -> {
                    var busy = network.diagnostics(level);
                    helper.assertTrue(busy.rebuilding() > 0 && !first.core.vaultAvailable(), "Large graph did not span ticks or exposed an unconfirmed route");
                    long stale = busy.staleDrafts();
                    level.removeBlock(cut, false);
                    helper.assertTrue(network.diagnostics(level).staleDrafts() > stale, "Rewiring retained a stale draft");
                    network.changed(level, second.receiver.getBlockPos());
                    network.tick(level);
                    int used = network.diagnostics(level).serverTickWork();
                    for (int i = 0; i < 20; i++) {
                        network.distance(level, first.core.tradePointId(), cut);
                        network.connected(level, first.core.tradePointId(), first.receiver.getBlockPos());
                    }
                    helper.assertTrue(network.diagnostics(level).serverTickWork() == used, "Read-only queries consumed rebuild work");
                    var nether = level.getServer().getLevel(Level.NETHER);
                    helper.assertTrue(nether != null && PlayerTradeLogisticsNetwork.get(nether).diagnostics(nether).serverTickWork() == used,
                        "Another dimension has a fresh allowance");
                    for (int i = 0; i < 10; i++) network.tick(level);
                    helper.assertTrue(network.diagnostics(level).serverTickWork() <= 64, "Repeated ticks reset the allowance");
                    var saved = network.save(new CompoundTag(), level.registryAccess());
                    var restored = PlayerTradeLogisticsNetwork.load(saved, level.registryAccess());
                    helper.assertTrue(!restored.connected(level, first.core.tradePointId(), first.receiver.getBlockPos())
                        && restored.ownerAt(helper.absolutePos(new BlockPos(16, 1, 16))) == null,
                        "Save/reload exposed or persisted an unfinished draft");
                    helper.runAfterDelay(3, () -> {
                        helper.assertTrue(second.core.vaultAvailable() && network.diagnostics(level).rebuilding() > 0,
                            "A small network starved behind the large graph");
                        settled(helper, first, second, () -> {
                            helper.assertTrue(first.receiver.tradePointId() == null && !first.core.vaultAvailable()
                                && first.vault.getInventoryOfBlock().getStackInSlot(0).getCount() == 12,
                                "Stale path rebound a disconnected warehouse or lost contents");
                            pipe(helper, 6, 3);
                            settled(helper, first, second, () -> {
                                helper.assertTrue(first.core.vaultAvailable() && second.core.vaultAvailable(), "Repaired routes did not recover");
                                first.core.pauseTrading(); second.core.pauseTrading();
                                for (int x = 7; x <= 18; x++) pipe(helper, x, 3);
                                helper.assertTrue(first.core.enableTrading() && second.core.enableTrading(), "Queued activation was rejected prematurely");
                                settled(helper, first, second, () -> {
                                    helper.assertTrue(first.core.isOpen() && !second.core.isOpen() && first.core.vaultAvailable(),
                                        "Concurrent asynchronous activation defeated first-core ownership");
                                    System.out.println("LOGISTICS BUDGET MEASUREMENT " + network.diagnostics(level));
                                    helper.succeed();
                                });
                            });
                        });
                    });
                });
            });
        });
    }
    private PlayerTradeLogisticsBudgetGameTests() {}
}
