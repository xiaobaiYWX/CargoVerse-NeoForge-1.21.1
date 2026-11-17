package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.trade.*;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class CargoBuilderEntitlementGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builder_license")
    public static void creativeAndSurvivalRequireLicenseButNotBlueprintPrintingReputation(
            GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var be = s.builder();
        var player = s.owner();
        var unregistered =
                FakePlayerFactory.get(
                        h.getLevel(), new GameProfile(UUID.randomUUID(), "UnregisteredBuilder"));
        unregistered.setGameMode(GameType.CREATIVE);
        unregistered.setPos(be.getBlockPos().getCenter());
        be.setOwner(unregistered.getUUID());
        h.assertTrue(
                !be.start(unregistered) && be.status.equals("license"),
                "Unregistered creative player started construction");
        be.setOwner(player.getUUID());
        var licenses = CargoShippingLicenseSavedData.get(h.getLevel());
        licenses.setExperience(player.getUUID(), 0);
        be.inputs.setItem(0, CargoBlueprints.create("cargoverse:aui/atlas_sd_m"));
        for (var mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
            player.setGameMode(mode);
            h.assertTrue(
                    !be.start(player) && be.status.equals("license") && !be.busy(),
                    "S license started M container in " + mode);
            h.assertTrue(
                    CargoBuilderGameTests.materialCount(be) == s.materials()
                            && !be.inputs.getItem(0).isEmpty(),
                    "Rejected license consumed materials or blueprint");
        }
        int experience =
                cn.or15.cargoverse.player.PlayerProfileDefinitionReloadListener.INSTANCE
                        .get()
                        .license()
                        .levels()
                        .stream()
                        .filter(t -> t.level().equals("M"))
                        .findFirst()
                        .orElseThrow()
                        .requiredExperience();
        licenses.setExperience(player.getUUID(), experience);
        var profiles = cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(h.getLevel());
        profiles.setManufacturerReputation(player.getUUID(), net.minecraft.resources.ResourceLocation.parse("cargoverse:spl"), 100000);
        profiles.setManufacturerReputation(player.getUUID(), net.minecraft.resources.ResourceLocation.parse("cargoverse:aui"), 0);
        for (var mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
            player.setGameMode(mode);
            h.assertTrue(
                    !be.start(player) && be.status.equals("materials") && !be.busy()
                        && CargoBuilderGameTests.materialCount(be) == s.materials(),
                    "Shared blueprint was reputation-gated or ignored missing materials in " + mode);
        }
        var recipe = CargoManufacturingRecipes.INSTANCE.get(
                net.minecraft.resources.ResourceLocation.parse("cargoverse:aui/atlas_sd_m"));
        h.assertTrue(recipe.requiredReputation().level() > 0, "Fixture must require printing reputation");
        var supply = cn.or15.cargoverse.manufacturing.builder.CargoBuilderMaterials.source(be);
        for (int slot = 0; slot < supply.getSlots(); slot++) supply.extractItem(slot, Integer.MAX_VALUE, false);
        int slot = 0;
        for (var cost : recipe.materials().itemCosts()) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(cost.ingredient().candidates().getFirst());
            supply.insertItem(slot++, new net.minecraft.world.item.ItemStack(item, cost.count()), false);
        }
        h.assertTrue(be.start(player), "Licensed player with zero manufacturer reputation could not build from shared blueprint");
        be.dismantle();
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builder_points")
    public static void activeConstructionReservesTheLastPointsAndCancellationReleasesThem(
            GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var first = s.builder();
        var player = s.owner();
        var other =
                CargoBuilderGameTests.setup(h, Direction.NORTH, new BlockPos(3, 1, 12)).builder();
        other.setOwner(player.getUUID());
        var repo = CargoInstanceRepository.get(h.getLevel());
        int budget = repo.dispatchPointUsage(player.getUUID(), "S").budget();
        int required =
                cn.or15.cargoverse.trade.CargoContainerOfferService.resolve(
                                "cargoverse:aui/atlas_sd_s")
                        .orElseThrow()
                        .container()
                        .dispatchPoints();
        h.assertTrue(budget >= required, "Invalid test point budget");
        long filler = 0;
        if (budget > required) {
            filler = repo.allocateId();
            var container =
                    new CargoContainerSnapshot(
                            "filler",
                            "",
                            "cargoverse:test",
                            "cargoverse:spl",
                            "S",
                            budget - required,
                            1,
                            1,
                            List.of("solid"),
                            List.of(),
                            "",
                            0);
            repo.save(
                    new CargoContainerInstance(
                            filler,
                            player.getUUID(),
                            "test",
                            "cargoverse:point_fixture",
                            container,
                            CargoLoad.EMPTY,
                            null,
                            "building",
                            "",
                            0,
                            0,
                            BlockPos.ZERO));
        }
        player.setPos(first.getBlockPos().getCenter());
        h.assertTrue(first.start(player), "Last available points could not be reserved");
        h.assertTrue(
                repo.dispatchPointUsage(player.getUUID(), "S").available() == 0,
                "Construction did not reserve points immediately");
        player.setPos(other.getBlockPos().getCenter());
        for (var mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
            player.setGameMode(mode);
            h.assertTrue(
                    !other.start(player) && other.status.equals("dispatch") && !other.busy(),
                    "Second builder exceeded budget in " + mode);
        }
        first.dismantle();
        h.assertTrue(
                repo.dispatchPointUsage(player.getUUID(), "S").available() == required,
                "Cancellation did not release points");
        h.assertTrue(other.start(player), "Released points could not be used by second builder");
        other.dismantle();
        if (filler != 0) repo.discardConstruction(filler);
        h.succeed();
    }
}
