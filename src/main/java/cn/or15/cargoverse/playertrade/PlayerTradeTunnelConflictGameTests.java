package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics")
@PrefixGameTestTemplate(false)
public final class PlayerTradeTunnelConflictGameTests {
    private static BlockPos position(GameTestHelper helper, Direction uphill, int x, int y, int z) {
        var right = uphill.getCounterClockWise();
        return helper.absolutePos(new BlockPos(12 + right.getStepX() * x + uphill.getStepX() * z, y,
            12 + right.getStepZ() * x + uphill.getStepZ() * z));
    }
    private static PlayerTradePointBlockEntity core(GameTestHelper helper, BlockPos pos, Direction facing, UUID owner) {
        var block = ModBlocks.PLAYER_TRADE_POINT.get();
        var state = block.defaultBlockState().setValue(PlayerTradePointBlock.FACING, facing);
        helper.getLevel().setBlock(pos, state, Block.UPDATE_ALL);
        block.setPlacedBy(helper.getLevel(), pos, state, null, ItemStack.EMPTY);
        var core = (PlayerTradePointBlockEntity)helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(core.setOwner(owner, "BridgeOwner"), "Core owner registration failed");
        return core;
    }
    private static void pipe(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(pos, ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
    }
    private static void incline(GameTestHelper helper, Direction uphill) {
        var level = helper.getLevel();
        var first = core(helper, position(helper, uphill, 2, 1, 2), uphill.getOpposite(), UUID.randomUUID());
        var second = core(helper, position(helper, uphill, 5, 2, 6), uphill.getOpposite(), UUID.randomUUID());
        for (int z : new int[]{3, 4}) pipe(helper, position(helper, uphill, 3, 1, z));
        for (int x = 3; x <= 6; x++) pipe(helper, position(helper, uphill, x, 2, 7));
        pipe(helper, position(helper, uphill, 3, 2, 6));
        helper.assertTrue(first.enableTrading() && second.enableTrading(), "Incline fixture networks did not activate independently");
        var bridge = position(helper, uphill, 3, 1, 5);
        pipe(helper, bridge);
        var network = PlayerTradeLogisticsNetwork.get(level);
        helper.assertTrue(network.rejectTunnelPlacement(level, bridge, null), "Inclined conflict not recognized: " + uphill
            + " bridge=" + PlayerTradeTunnelConnections.effective(level, bridge)
            + " lower=" + PlayerTradeTunnelConnections.effective(level, position(helper, uphill, 3, 1, 4))
            + " upper=" + PlayerTradeTunnelConnections.effective(level, position(helper, uphill, 3, 2, 6))
            + " owners=" + network.ownerAt(position(helper, uphill, 3, 1, 4)) + "/" + network.ownerAt(position(helper, uphill, 3, 2, 6)));
        network.tick(level);
        helper.assertTrue(level.getBlockState(bridge).isAir() && first.isOpen() && second.isOpen(), "Inclined bridge was not broken: " + uphill);
        helper.assertTrue(first.tradePointId().equals(network.ownerAt(position(helper, uphill, 3, 1, 4)))
            && second.tradePointId().equals(network.ownerAt(position(helper, uphill, 3, 2, 6))), "Inclined break changed an existing network's owner");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges") public static void northInclinedBridgeBreaks(GameTestHelper helper) { incline(helper, Direction.NORTH); }
    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges") public static void eastInclinedBridgeBreaks(GameTestHelper helper) { incline(helper, Direction.EAST); }
    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges") public static void southInclinedBridgeBreaks(GameTestHelper helper) { incline(helper, Direction.SOUTH); }
    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges") public static void westInclinedBridgeBreaks(GameTestHelper helper) { incline(helper, Direction.WEST); }

    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges")
    public static void activeCorePortConflictsButItsOrdinaryWallDoesNot(GameTestHelper helper) {
        var level = helper.getLevel();
        var first = core(helper, helper.absolutePos(new BlockPos(2, 1, 2)), Direction.NORTH, UUID.randomUUID());
        var second = core(helper, helper.absolutePos(new BlockPos(6, 1, 2)), Direction.NORTH, UUID.randomUUID());
        pipe(helper, helper.absolutePos(new BlockPos(3, 1, 3)));
        helper.assertTrue(first.enableTrading() && second.enableTrading(), "Core-port fixture failed to activate");
        for (int x = 4; x <= 6; x++) pipe(helper, helper.absolutePos(new BlockPos(x, 1, 3)));
        var network = PlayerTradeLogisticsNetwork.get(level); network.tick(level);
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(6, 1, 3))).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get()), "Ordinary core wall was treated as an inlet");
        var bridge = helper.absolutePos(new BlockPos(7, 1, 3));
        var snapshot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, bridge);
        pipe(helper, bridge);
        var builder = FakePlayerFactory.get(level, new GameProfile(first.ownerId(), "ForeignBridgeBuilder"));
        var event = new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(snapshot, level.getBlockState(bridge.north()), builder);
        PlayerTradeLogisticsEvents.placed(event);
        helper.assertTrue(!event.isCanceled(), "Conflict both canceled/refunded placement and queued a dropped item");
        network.tick(level);
        helper.assertTrue(level.getBlockState(bridge).isAir() && first.isOpen() && second.isOpen(), "Empty active core's actual inlet did not reject another network");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges")
    public static void aSameTickCutDoesNotMistakeReleasedBranchesForAnotherActiveNetwork(GameTestHelper helper) {
        var level = helper.getLevel();
        var first = core(helper, helper.absolutePos(new BlockPos(2, 1, 2)), Direction.NORTH, UUID.randomUUID());
        var second = core(helper, helper.absolutePos(new BlockPos(6, 1, 2)), Direction.NORTH, UUID.randomUUID());
        for (int x : new int[]{3, 4, 5, 7}) pipe(helper, helper.absolutePos(new BlockPos(x, 1, 3)));
        helper.assertTrue(first.enableTrading() && second.enableTrading(), "Cut fixture did not activate separately");
        var network = PlayerTradeLogisticsNetwork.get(level);
        var orphan = helper.absolutePos(new BlockPos(5, 1, 3));
        helper.assertTrue(first.tradePointId().equals(network.ownerAt(orphan)), "Fixture did not initially own the branch");
        level.removeBlock(helper.absolutePos(new BlockPos(3, 1, 3)), false);
        var bridge = helper.absolutePos(new BlockPos(6, 1, 3)); pipe(helper, bridge);
        network.tick(level);
        helper.assertTrue(level.getBlockState(bridge).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())
            && second.tradePointId().equals(network.ownerAt(orphan)), "Stale pre-cut ownership incorrectly broke a legal connection");
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_bridges")
    public static void sameOwnerStillCannotBridgeDifferentTradePointsAndPlacementIsNotRefundedTwice(GameTestHelper helper) {
        var level = helper.getLevel(); var owner = UUID.randomUUID();
        PlayerTradePointBlockEntity first, second;
        int quota = cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner.get();
        try {
            cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner.set(Math.max(2, quota));
            first = core(helper, helper.absolutePos(new BlockPos(2, 1, 2)), Direction.NORTH, owner);
            second = core(helper, helper.absolutePos(new BlockPos(6, 1, 2)), Direction.NORTH, owner);
        } finally { cn.or15.cargoverse.config.CargoVerseConfig.playerTradePointMaxPerOwner.set(quota); }
        pipe(helper, helper.absolutePos(new BlockPos(3, 1, 3))); pipe(helper, helper.absolutePos(new BlockPos(7, 1, 3)));
        helper.assertTrue(first.enableTrading() && second.enableTrading(), "Same-owner networks did not activate");
        pipe(helper, helper.absolutePos(new BlockPos(4, 1, 3))); pipe(helper, helper.absolutePos(new BlockPos(5, 1, 3)));
        var builder = FakePlayerFactory.get(level, new GameProfile(owner, "BridgeBuilder"));
        builder.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var stack = new ItemStack(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get(), 2);
        builder.getInventory().setItem(0, stack);
        var bridge = helper.absolutePos(new BlockPos(6, 1, 3)); builder.setPos(bridge.getCenter());
        stack.useOn(new UseOnContext(builder, InteractionHand.MAIN_HAND, new BlockHitResult(bridge.getCenter(), Direction.UP, bridge, false)));
        PlayerTradeLogisticsNetwork.get(level).tick(level);
        helper.assertTrue(level.getBlockState(bridge).isAir() && stack.getCount() == 1, "Conflicting placement was not consumed once before native break");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(bridge));
        helper.assertTrue(drops.stream().filter(drop -> drop.getItem().is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().asItem()))
            .mapToInt(drop -> drop.getItem().getCount()).sum() == 1, "Placement refund plus drop duplicated or lost the tunnel item");
        // An extra branch of one core is not a cross-trade-point connection.
        var branch = helper.absolutePos(new BlockPos(3, 1, 4)); pipe(helper, branch);
        PlayerTradeLogisticsNetwork.get(level).tick(level);
        helper.assertTrue(level.getBlockState(branch).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get()), "Same-network branch was incorrectly broken");
        second.pauseTrading(); pipe(helper, bridge); PlayerTradeLogisticsNetwork.get(level).tick(level);
        helper.assertTrue(level.getBlockState(bridge).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get()), "Inactive second core still caused a conflict");
        helper.succeed();
    }
}
