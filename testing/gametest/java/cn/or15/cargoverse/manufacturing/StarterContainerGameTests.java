package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoDeleteService;
import cn.or15.cargoverse.registration.PlayerLicenseCancellationService;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.*;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class StarterContainerGameTests {
    private static final String BASIC = "cargoverse:aui/starter_atlas_sd_s";

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_reservation")
    public static void simultaneousBuildersShareOneStarterSlotEvenAbovePointBudget(
            GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var first = s.builder();
        var player = s.owner();
        var level = h.getLevel();
        var second =
                CargoBuilderGameTests.setup(h, Direction.NORTH, new BlockPos(3, 1, 12)).builder();
        second.setOwner(player.getUUID());
        var repo = CargoInstanceRepository.get(level);
        var filler =
                new CargoContainerSnapshot(
                        "ordinary",
                        "",
                        "",
                        "",
                        "S",
                        100000,
                        1,
                        1,
                        List.of("solid"),
                        List.of(),
                        "",
                        0);
        repo.save(
                new CargoContainerInstance(
                        repo.allocateId(),
                        player.getUUID(),
                        "ordinary",
                        "test:ordinary",
                        filler,
                        CargoLoad.EMPTY,
                        null,
                        "active",
                        "",
                        0,
                        0,
                        BlockPos.ZERO));
        int before = repo.dispatchPointUsage(player.getUUID(), "S").occupied();
        first.inputs.setItem(0, CargoBlueprints.create(BASIC));
        player.setPos(first.getBlockPos().getCenter());
        h.assertTrue(first.start(player), "Starter needed spare dispatch points: " + first.status);
        long id = first.visualJobId();
        var asset = repo.peekById(id);
        h.assertTrue(
                asset.starterContainer()
                        && asset.container().dispatchPoints() == 0
                        && repo.dispatchPointUsage(player.getUUID(), "S").occupied() == before,
                "Starter reservation consumed dispatch points");
        var decoded =
                CargoContainerSavedData.load(
                        CargoContainerSavedData.get(level)
                                .save(new CompoundTag(), level.registryAccess()),
                        level.registryAccess());
        h.assertTrue(
                decoded.ownedBy(player.getUUID()).stream()
                        .anyMatch(a -> a.containerId() == id && a.starterContainer()),
                "Starter flag did not persist");
        second.inputs.setItem(0, CargoBlueprints.create("cargoverse:spl/starter_courier_mc_s"));
        player.setPos(second.getBlockPos().getCenter());
        h.assertTrue(
                !second.start(player) && second.status.equals("starter_owned"),
                "Another starter model bypassed global ownership limit");
        h.assertTrue(
                !PlayerShippingProfileCargoDeleteService.delete(player, id).success(),
                "Archive deleted an in-progress starter reservation");
        h.assertTrue(PlayerLicenseCancellationService.cancel(player), "Cancellation failed");
        CargoBuilderGameTests.registerBuilder(h, player);
        h.assertTrue(
                !second.start(player) && second.status.equals("starter_owned"),
                "Re-registration reset starter ownership");
        first.dismantle();
        second.inputs.setItem(0, CargoBlueprints.create(BASIC));
        h.assertTrue(
                !repo.ownsStarterContainer(player.getUUID()) && second.start(player),
                "Cancelled build did not release starter slot: " + second.status);
        second.dismantle();
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 65, batch = "starter_completed")
    public static void completedStarterRemainsExclusiveUntilActuallyDeleted(GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var first = s.builder();
        var player = s.owner();
        var level = h.getLevel();
        first.inputs.setItem(0, CargoBlueprints.create(BASIC));
        h.assertTrue(first.start(player), "Starter build failed");
        long id = first.visualJobId();
        first.job().putInt("Duration", 1);
        h.runAfterDelay(
                25,
                () -> {
                    var repo = CargoInstanceRepository.get(level);
                    var asset = repo.peekById(id);
                    h.assertTrue(
                            !first.busy()
                                    && asset != null
                                    && asset.physical() != null
                                    && asset.starterContainer(),
                            "Starter did not complete normally");
                    var second =
                            CargoBuilderGameTests.setup(h, Direction.NORTH, new BlockPos(3, 1, 12))
                                    .builder();
                    second.setOwner(player.getUUID());
                    second.inputs.setItem(0, CargoBlueprints.create(BASIC));
                    player.setPos(second.getBlockPos().getCenter());
                    h.assertTrue(
                            !second.start(player) && second.status.equals("starter_owned"),
                            "Completed asset did not hold starter slot");
                    CargoRemovalHelper.request(level, id);
                    h.assertTrue(
                            !repo.ownsStarterContainer(player.getUUID()) && second.start(player),
                            "Deleted asset did not release starter slot: " + second.status);
                    second.dismantle();
                    h.succeed();
                });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_free_print")
    public static void printerAllowsRepeatedFreeBlueprintsWithoutCreatingAssets(GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var player = s.owner();
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(10, 1, 10));
        var state = ModBlocks.CARGO_MANUFACTURING_PLATFORM.get().defaultBlockState();
        level.setBlock(pos, state, 3);
        CargoManufacturingPlatformBlock.placeMissingParts(level, pos, Direction.NORTH);
        var be = (CargoManufacturingPlatformBlockEntity) level.getBlockEntity(pos);
        String point = "starter-print-" + UUID.randomUUID();
        TradePointEconomySavedData.get(level)
                .registerTradePoint(
                        point,
                        new TradePointRegistration(
                                "cargoverse:market/test_station/a",
                                level.dimension().location().toString(),
                                new BlockPos(1000000, 80, 1000000),
                                Map.of(
                                        CargoManufacturingOfferService.MODULE_ID,
                                        new TradePointModuleBinding(
                                                0,
                                                ResourceLocation.parse(
                                                        "cargoverse:market/test_station/all_containers")))));
        be.bindTradePointInstance(point);
        var catalog = CargoManufacturingOfferService.catalog(level, point);
        var selected =
                catalog.offers().stream()
                        .filter(o -> o.container().container().id().toString().equals(BASIC))
                        .findFirst()
                        .orElseThrow();
        h.assertTrue(
                selected.price() == 0
                        && CargoManufacturingRecipes.INSTANCE
                                        .get(ResourceLocation.parse(BASIC))
                                        .blueprintCost()
                                        .amount()
                                == 0,
                "Starter fee was not zero");
        while (be.display().recipeIndex() != catalog.offers().indexOf(selected)) be.changeRecipe(1);
        var repo = CargoInstanceRepository.get(level);
        repo.save(
                new CargoContainerInstance(
                        repo.allocateId(),
                        player.getUUID(),
                        "owned-basic",
                        BASIC,
                        CargoContainerSnapshot.EMPTY,
                        CargoLoad.EMPTY,
                        null,
                        "active",
                        "",
                        0,
                        0,
                        BlockPos.ZERO,
                        true));
        int before = repo.ownedBy(player.getUUID()).size();
        player.getInventory().clearContent();
        for (int i = 0; i < 3; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, CargoBlueprints.blank());
            h.assertTrue(
                    be.interactFuser(player) && be.makeSelected(player),
                    "Free starter printing failed without wallet");
            h.assertTrue(
                    BASIC.equals(CargoBlueprints.recipe(be.blueprint()).toString()),
                    "Wrong starter recipe printed");
            h.assertTrue(be.interactFuser(player), "Printed blueprint could not be collected");
        }
        h.assertTrue(
                repo.ownedBy(player.getUUID()).size() == before,
                "Printing reserved a starter asset");
        h.succeed();
    }
}
