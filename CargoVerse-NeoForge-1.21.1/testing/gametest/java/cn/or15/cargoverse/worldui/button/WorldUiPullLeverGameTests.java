package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.dev.DevFixtures;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.action.WorldUiActionRegistry;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.action.WorldUiInteractionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_inspection")
@PrefixGameTestTemplate(false)
public final class WorldUiPullLeverGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 40)
    public static void returningLeverBlocksEveryPlayerUntilItReachesRest(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(4, 3, 4));
        helper.getLevel().setBlock(pos, DevFixtures.INSTRUMENT_TEST_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        var actions = new WorldUiActionRegistry();
        var count = new java.util.concurrent.atomic.AtomicInteger();
        actions.register(ResourceLocation.parse("cargoverse:instrument_test/pull_lever"), ctx -> {
            count.incrementAndGet(); return WorldUiActionResult.success();
        });
        var service = new WorldUiInteractionService(WorldUiDefinitionRegistry.GLOBAL, actions);
        var first = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LeverFirst"));
        var second = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LeverSecond"));
        for (var player : java.util.List.of(first, second)) {
            player.setPos(pos.getX() + 0.5, pos.getY() - 2 - player.getEyeHeight(), pos.getZ() + 0.5);
            player.setXRot(-90); player.setYRot(0);
        }
        var hit = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), Direction.DOWN, pos, false);
        helper.runAtTickTime(1, () -> {
            service.dispatch(first, pos, hit);
            service.dispatch(first, pos, hit);
            helper.assertTrue(count.get() == 0, "Lever acted before its pull animation completed");
        });
        helper.runAtTickTime(2, () -> {
            service.dispatch(first, pos, hit); service.dispatch(second, pos, hit);
            helper.assertTrue(count.get() == 0, "Pulling lever accepted another action or acted early");
        });
        helper.runAtTickTime(4, () -> helper.assertTrue(count.get() == 0, "Lever acted before four ticks elapsed"));
        helper.runAtTickTime(6, () -> helper.assertTrue(count.get() == 1, "Fully pulled lever did not act exactly once"));
        helper.runAtTickTime(15, () -> {
            service.dispatch(second, pos, hit);
            helper.assertTrue(count.get() == 1, "Second press acted before finishing its pull");
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count.get() == 2, "Lever did not unlock and act after its second pull");
            helper.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void delayedPressCannotActAfterLeavingOrReplacingTheController(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(4, 3, 4));
        var state = DevFixtures.INSTRUMENT_TEST_BLOCK.get().defaultBlockState();
        helper.getLevel().setBlock(pos, state, Block.UPDATE_ALL);
        var actions = new WorldUiActionRegistry();
        var count = new java.util.concurrent.atomic.AtomicInteger();
        actions.register(ResourceLocation.parse("cargoverse:instrument_test/pull_lever"), ctx -> {
            count.incrementAndGet(); return WorldUiActionResult.success();
        });
        var service = new WorldUiInteractionService(WorldUiDefinitionRegistry.GLOBAL, actions);
        var player = FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LeverLeaves"));
        var origin = new Vec3(pos.getX() + 0.5, pos.getY() - 2 - player.getEyeHeight(), pos.getZ() + 0.5);
        player.setPos(origin); player.setXRot(-90); player.setYRot(0);
        var hit = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), Direction.DOWN, pos, false);
        helper.runAtTickTime(1, () -> {
            service.dispatch(player, pos, hit);
            player.setPos(origin.add(20, 0, 0));
        });
        helper.runAtTickTime(6, () -> helper.assertTrue(count.get() == 0, "Distant player executed a queued action"));
        helper.runAtTickTime(15, () -> {
            player.setPos(origin);
            service.dispatch(player, pos, hit);
            helper.getLevel().removeBlock(pos, false);
            helper.getLevel().setBlock(pos, state, Block.UPDATE_ALL);
        });
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(count.get() == 0, "Queued action reached a replacement controller");
            helper.succeed();
        });
    }
}
