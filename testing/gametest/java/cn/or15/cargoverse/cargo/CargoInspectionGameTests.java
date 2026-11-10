package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("cargoverse_inspection")
@PrefixGameTestTemplate(false)
public final class CargoInspectionGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void pdaOpensProtectedCargoBeforeBlockUseIsCancelled(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CargoPda"));
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        player.setPos(Vec3.atCenterOf(pos.south(2)));
        // Deliberately look away: the validated interaction target must not be raycast again.
        player.setXRot(-90);
        var repo = CargoInstanceRepository.get(level);
        long id = repo.allocateId();
        var physical = new CargoPhysicalState(level.dimension().location().toString(), "", "", 0,
            "test:pda", pos, 1, 1, 1, 1);
        repo.save(new CargoContainerInstance(id, player.getUUID(), "pda-test", "test:pda",
            CargoContainerSnapshot.EMPTY, CargoLoad.EMPTY, physical, "active", "", 0, 0, pos));
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CARGO_INFORMATION_PDA.get()));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
            var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(event.isCanceled() && event.getCancellationResult() == InteractionResult.CONSUME,
                "PDA did not open its server session before cargo protection cancelled use");
            helper.assertTrue(CargoInspectionService.accessible(player, pos) != null,
                "Nearby read-only inspection incorrectly depends on the server's delayed aim");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(event.isCanceled() && event.getCancellationResult() == InteractionResult.FAIL,
                "PDA exception weakened ordinary cargo protection");
            helper.assertTrue(CargoInspectionService.accessible(player, pos) == null,
                "Inspection remained available without a PDA");

            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.CARGO_INFORMATION_PDA.get()));
            event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos, hit);
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(event.isCanceled() && event.getCancellationResult() == InteractionResult.CONSUME,
                "Main-hand protection prevented the offhand PDA from opening inspection");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CARGO_INFORMATION_PDA.get()));
            player.setPos(Vec3.atCenterOf(pos.south(10)));
            helper.assertTrue(CargoInspectionService.accessible(player, pos) == null,
                "Inspection bypassed its eight-block range");
        } finally {
            repo.remove(id);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }
}
