package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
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

import java.util.List;
import java.util.UUID;

@GameTestHolder("cargoverse_inspection")
@PrefixGameTestTemplate(false)
public final class CargoInspectionGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void pdaOutlinesOnlyNearbyOwnedCargo(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CargoOutline"));
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        player.setPos(Vec3.atCenterOf(pos.south(2)));
        var repository = CargoInstanceRepository.get(level);
        var owned = assembleOutlineCargo(helper, player.getUUID(), pos);
        var foreign = assembleOutlineCargo(helper, UUID.randomUUID(), pos.east(3));
        var pending = assembleOutlineCargo(helper, player.getUUID(), pos.west(3));
        var physics = CargoPhysicsAdapters.current();

        helper.runAfterDelay(3, () -> {
            try {
                helper.assertTrue(CargoOwnershipOutlines.nearby(player) == null, "Outlines without a PDA");
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.CARGO_INFORMATION_PDA.get()));
                repository.queuePhysicalRemoval(pending.containerId());
                var nearby = CargoOwnershipOutlines.nearby(player);
                helper.assertTrue(nearby != null && nearby.subLevels().equals(List.of(UUID.fromString(owned.physical().physicsId()))),
                    "Missing owned structure or included foreign/pending cargo");
                player.setPos(Vec3.atCenterOf(pos.south(CargoOwnershipOutlines.RANGE + 4)));
                var distant = CargoOwnershipOutlines.nearby(player);
                helper.assertTrue(distant.subLevels().isEmpty(), "Cargo outside the PDA range was included");
            } finally {
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                for (var cargo : List.of(owned, foreign, pending)) {
                    physics.removeContainer(level, cargo.containerId(), cargo.physical());
                    repository.remove(cargo.containerId());
                }
            }
            helper.succeed();
        });
    }

    private static CargoContainerInstance assembleOutlineCargo(GameTestHelper helper, UUID owner, BlockPos pos) {
        var level = helper.getLevel();
        var repository = CargoInstanceRepository.get(level);
        long id = repository.allocateId();
        var physical = new CargoPhysicalState(level.dimension().location().toString(), "", "", 0,
            "test:pda", pos, 1, 1, 1, 1);
        level.setBlockAndUpdate(pos, Blocks.IRON_BLOCK.defaultBlockState());
        var assembly = CargoPhysicsAdapters.current().assembleContainer(level, id, physical, List.of(pos));
        helper.assertTrue(assembly.assembled(), "Test cargo did not assemble: " + assembly);
        var assembled = physical.withPhysics(assembly.provider(), assembly.physicsId(), assembly.runtimeId());
        var asset = new CargoContainerInstance(id, owner, "pda-test", "test:pda",
            CargoContainerSnapshot.EMPTY, CargoLoad.EMPTY, assembled, "active", "", 0, 0, pos);
        repository.save(asset);
        return asset;
    }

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
