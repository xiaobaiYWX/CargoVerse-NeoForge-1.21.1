package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.trade.*;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class CargoBlueprintFuserGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "printer_reputation")
    public static void reputationIsPersonalAndIndependentOfStationModuleProsperity(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(10, 1, 10));
        level.setBlock(pos, ModBlocks.CARGO_MANUFACTURING_PLATFORM.get().defaultBlockState(), 3);
        CargoManufacturingPlatformBlock.placeMissingParts(level, pos, Direction.NORTH);
        var be = (CargoManufacturingPlatformBlockEntity) level.getBlockEntity(pos);
        String station = "printer-reputation-fixture";
        TradePointEconomySavedData.get(level).registerTradePoint(station,
            new TradePointRegistration("cargoverse:market/test_station/a",
                level.dimension().location().toString(), new BlockPos(1000000, 80, 1000000),
                Map.of(CargoManufacturingOfferService.MODULE_ID, new TradePointModuleBinding(5,
                    ResourceLocation.parse("cargoverse:market/test_station/all_containers")))));
        be.bindTradePointInstance(station);
        var catalog = CargoManufacturingOfferService.catalog(level, station);
        int index = java.util.stream.IntStream.range(0, catalog.offers().size())
            .filter(i -> catalog.offers().get(i).container().container().id().toString()
                .equals("cargoverse:aui/atlas_sd_m")).findFirst().orElseThrow();
        while (be.display().recipeIndex() != index) be.changeRecipe(1);
        var low = player(h, "LowRepPrinter");
        var high = player(h, "HighRepPrinter");
        CargoBuilderGameTests.registerBuilder(h, low);
        CargoBuilderGameTests.registerBuilder(h, high);
        var lowWallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        var highWallet = lowWallet.copy();
        VoidSettlementUnitItem.setBalance(lowWallet, 100000);
        VoidSettlementUnitItem.setBalance(highWallet, 100000);
        low.getInventory().setItem(1, lowWallet);
        high.getInventory().setItem(1, highWallet);
        low.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, CargoBlueprints.blank());
        be.interactFuser(low);
        var profiles = cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(level);
        var aui = ResourceLocation.parse("cargoverse:aui");
        profiles.setManufacturerReputation(low.getUUID(), ResourceLocation.parse("cargoverse:spl"), 100000);
        profiles.setManufacturerReputation(high.getUUID(), aui, 100);
        h.assertTrue(!be.makeSelected(low) && CargoBlueprints.isBlank(be.blueprint())
            && VoidSettlementUnitItem.balance(lowWallet) == 100000,
            "Locked player printed or lost currency/carrier");
        h.assertTrue(be.makeSelected(high), "Personal reputation failed to unlock at low-prosperity station");
        h.assertTrue(VoidSettlementUnitItem.balance(highWallet) == 100000 - catalog.offers().get(index).price(),
            "Unlocked print fee incorrect");
        be.interactFuser(high);
        low.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, CargoBlueprints.blank());
        be.interactFuser(low);
        h.assertTrue(!be.makeSelected(low) && CargoBlueprints.isBlank(be.blueprint()),
            "Shared terminal cached another player's unlock");
        profiles.setManufacturerReputation(low.getUUID(), aui, 99);
        h.assertTrue(!be.makeSelected(low), "Raw reputation points were treated as levels");
        profiles.setManufacturerReputation(low.getUUID(), aui, 100);
        h.assertTrue(be.makeSelected(low), "Exact reputation threshold did not unlock");
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "printer_fuser")
    public static void publicSlotPrintsOncePersistsAndDropsOnMemberRemoval(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(10, 1, 10));
        var state = ModBlocks.CARGO_MANUFACTURING_PLATFORM.get().defaultBlockState();
        level.setBlock(pos, state, 3);
        CargoManufacturingPlatformBlock.placeMissingParts(level, pos, Direction.NORTH);
        var be = (CargoManufacturingPlatformBlockEntity) level.getBlockEntity(pos);
        var owner = player(h, "printer-payer");
        var visitor = player(h, "printer-visitor");
        owner.setItemInHand(
                net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
        h.assertTrue(!be.interactFuser(owner), "Fuser accepted a non-blueprint");
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, CargoBlueprints.blank());
        h.assertTrue(
                be.interactFuser(owner) && owner.getMainHandItem().isEmpty(),
                "Blank was not transferred");
        h.assertTrue(
                be.interactFuser(visitor) && be.blueprint().isEmpty(),
                "Another player could not retrieve blank");
        visitor.getInventory().clearContent();
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, CargoBlueprints.blank());
        be.interactFuser(owner);
        String id = "printer-fixture";
        TradePointEconomySavedData.get(level)
                .registerTradePoint(
                        id,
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
        be.bindTradePointInstance(id);
        var catalog = CargoManufacturingOfferService.catalog(level, id);
        h.assertTrue(
                !catalog.offers().isEmpty(),
                "Fixture catalog empty; active="
                        + TradePointRegistrationService.isActive(level, id)
                        + " definition="
                        + (CargoManufacturingPlatformDefinitionReloadListener.INSTANCE.get(
                                        "cargoverse:market/test_station/all_containers")
                                != null));
        var selected =
                catalog.offers().stream()
                        .filter(o -> cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get()
                            .manufacturingForContainer(o.container().container().id()).orElseThrow().requiredReputation().level() == 0 && o.price() > 0)
                        .findFirst()
                        .orElseThrow();
        be.changeRecipe(catalog.offers().indexOf(selected));
        // changeRecipe moves by one, so explicitly walk to the desired entry.
        while (be.display().recipeIndex() != catalog.offers().indexOf(selected)) be.changeRecipe(1);
        h.assertTrue(
                !be.makeSelected(owner) && CargoBlueprints.isBlank(be.blueprint()),
                "Insufficient payment consumed blank");
        var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(wallet, 100000);
        owner.getInventory().setItem(1, wallet);
        h.assertTrue(
                be.makeSelected(owner),
                "Printing failed without construction materials or spawn locator");
        h.assertTrue(
                VoidSettlementUnitItem.balance(wallet) == 100000 - selected.price(),
                "Wrong print fee");
        h.assertTrue(!be.makeSelected(owner), "Printed blueprint was overwritten");
        h.assertTrue(
                VoidSettlementUnitItem.balance(wallet) == 100000 - selected.price(),
                "Second print charged twice");
        var saved = be.saveWithoutMetadata(level.registryAccess());
        var restored = new CargoManufacturingPlatformBlockEntity(pos, state);
        restored.loadWithComponents(saved, level.registryAccess());
        h.assertTrue(
                ItemStack.isSameItemSameComponents(restored.blueprint(), be.blueprint()),
                "Fuser content did not persist");
        h.assertTrue(be.interactFuser(visitor), "Visitor could not collect printed blueprint");
        h.assertTrue(
                visitor.getInventory().items.stream()
                        .anyMatch(s -> CargoBlueprints.recipe(s) != null),
                "Printed data was lost on retrieval");
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, CargoBlueprints.blank());
        be.interactFuser(owner);
        level.removeBlock(
                CargoManufacturingPlatformBlock.Part.TOP_BACK_CENTER.position(pos, Direction.NORTH),
                false);
        h.assertTrue(level.getBlockEntity(pos) == null, "Member removal retained controller");
        long drops =
                level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5)).stream()
                        .filter(e -> CargoBlueprints.isBlank(e.getItem()))
                        .mapToInt(e -> e.getItem().getCount())
                        .sum();
        h.assertTrue(drops == 1, "Fuser did not drop exactly one blueprint");
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        var p =
                FakePlayerFactory.get(
                        h.getLevel(),
                        new GameProfile(
                                UUID.nameUUIDFromBytes(
                                        name.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                                name));
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        return p;
    }
}
