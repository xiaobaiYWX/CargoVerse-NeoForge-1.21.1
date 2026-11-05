package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registration.*;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class StarterBlueprintGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_blueprint")
    public static void registrationClaimsOneBlueprintWithoutSpawningAndReRegistrationResetsIt(
            GameTestHelper h) {
        var setup = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var player = setup.owner();
        var level = h.getLevel();
        var profiles = PlayerShippingProfileSavedData.get(level);
        var repo = CargoInstanceRepository.get(level);
        var definition =
                cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE
                        .get()
                        .manufacturer(profiles.licenseManufacturer(player.getUUID()))
                        .orElseThrow();
        var recipe =
                cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE
                        .get()
                        .manufacturingForContainer(definition.starterContainer())
                        .orElseThrow();
        int before = repo.ownedBy(player.getUUID()).size();
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.CLAIMED,
                "Starter blueprint claim failed without spawn locator");
        var delivered =
                player.getInventory().items.stream()
                        .filter(i -> recipe.id().equals(CargoBlueprints.recipe(i)))
                        .findFirst()
                        .orElseThrow();
        h.assertTrue(
                delivered.getCount() == 1 && repo.ownedBy(player.getUUID()).size() == before,
                "Claim spawned or registered cargo asset");
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.ALREADY_CLAIMED,
                "Repeated claim succeeded");
        player.getInventory().clearContent();
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.ALREADY_CLAIMED,
                "Destroying blueprint reset claim");
        h.assertTrue(
                PlayerShippingProfileSavedData.load(
                                profiles.save(
                                        new net.minecraft.nbt.CompoundTag(),
                                        level.registryAccess()),
                                level.registryAccess())
                        .starterEntitlement(player.getUUID())
                        .blueprintClaimed(),
                "Claim state did not persist");
        long id = repo.allocateId();
        repo.save(
                new CargoContainerInstance(
                        id,
                        player.getUUID(),
                        "test",
                        "cargoverse:aui/atlas_sd_s",
                        CargoContainerSnapshot.EMPTY,
                        CargoLoad.EMPTY,
                        null,
                        "active",
                        "",
                        0,
                        0,
                        BlockPos.ZERO,
                        true));
        h.assertTrue(PlayerLicenseCancellationService.cancel(player), "Cancellation failed");
        h.assertTrue(
                repo.peekById(id) != null && !repo.isRemovalPending(id),
                "Cancellation deleted cargo assets");
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.NOT_REGISTERED,
                "Unregistered claim succeeded");
        CargoBuilderGameTests.registerBuilder(h, player);
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.CLAIMED,
                "Re-registration did not grant new claim");
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.ALREADY_CLAIMED,
                "Re-registration allowed more than one claim");
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_blueprint_full")
    public static void fullInventoryDropsBlueprintOnceInsteadOfLosingIt(GameTestHelper h) {
        var setup = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var player = setup.owner();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.CLAIMED,
                "Full inventory prevented claim");
        h.assertTrue(
                StarterBlueprintService.claim(player).status()
                        == StarterBlueprintService.Status.ALREADY_CLAIMED,
                "Full inventory repeated claim");
        int count =
                h
                        .getLevel()
                        .getEntitiesOfClass(
                                ItemEntity.class, new AABB(player.blockPosition()).inflate(4))
                        .stream()
                        .filter(e -> CargoBlueprints.recipe(e.getItem()) != null)
                        .mapToInt(e -> e.getItem().getCount())
                        .sum();
        h.assertTrue(count == 1, "Full inventory lost or duplicated blueprint");
        h.succeed();
    }
}
