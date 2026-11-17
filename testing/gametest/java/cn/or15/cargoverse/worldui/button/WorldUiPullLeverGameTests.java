package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.registry.ModBlocks;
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
        helper.getLevel().setBlock(pos, ModBlocks.INSTRUMENT_TEST_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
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
            helper.assertTrue(count.get() == 1, "Initial lever click did not reach its action");
        });
        helper.runAtTickTime(2, () -> {
            service.dispatch(first, pos, hit); service.dispatch(second, pos, hit);
            helper.assertTrue(count.get() == 1, "Returning lever accepted another action");
        });
        helper.runAtTickTime(15, () -> {
            service.dispatch(second, pos, hit);
            helper.assertTrue(count.get() == 2, "Lever did not unlock after its 14 tick return");
            helper.succeed();
        });
    }
}
