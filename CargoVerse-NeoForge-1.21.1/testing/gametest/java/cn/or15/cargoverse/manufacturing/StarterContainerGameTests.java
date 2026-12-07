package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoDeleteService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registration.PlayerLicenseCancellationService;
import cn.or15.cargoverse.registration.PlayerRegistrationService;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.*;
import cn.or15.cargoverse.worldui.terminal.LicenseRegistrationTerminalWorldUi;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class StarterContainerGameTests {
    private static final String BASIC = "cargoverse:aui/origin_s";

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_reservation")
    public static void simultaneousBuildersShareOneStarterSlotEvenAbovePointBudget(
            GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var first = s.builder();
        var player = s.owner();
        var level = h.getLevel();
        var second =
                CargoBuilderGameTests.setup(h, Direction.NORTH, new BlockPos(3, 1, 12)).builder();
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
        second.inputs.setItem(0, CargoBlueprints.create("cargoverse:spl/parcel_s"));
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
                    h.assertTrue(PlayerLicenseCancellationService.cancel(player), "Cancellation failed");
                    h.assertTrue(repo.peekById(id) != null && repo.ownsStarterContainer(player.getUUID()),
                        "Cancellation removed completed starter");
                    CargoBuilderGameTests.registerBuilder(h, player);
                    var second =
                            CargoBuilderGameTests.setup(h, Direction.NORTH, new BlockPos(3, 1, 12))
                                    .builder();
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


    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_registration")
    public static void registrationGiftsOnlySigningBlueprintAndCanRepeatAfterCancellation(GameTestHelper h) {
        var player = CargoBuilderGameTests.setup(h, Direction.NORTH).owner();
        PlayerLicenseCancellationService.cancel(player);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var level = h.getLevel();
        var profiles = cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(level);
        String[][] stations = {
            {"aui", "factory/sky_station/airship_yard", "aui_industry"},
            {"spl", "market/sky_station/skycity_market", "spl_logistics"},
            {"dmc", "factory/sky_station/heavy_works", "dmc_mining"},
            {"vbs", "factory/sky_station/biosystems_station", "oasis_agriculture"},
            {"hec", "factory/sky_station/chemical_works", "hec_energy"},
            {"hri", "factory/sky_station/precision_center", "hri_research"},
            {"bds", "factory/sky_station/defense_arsenal", "bds_defense"},
            {"rex", "resource/sky_station/remnant_exchange", "rex_exchange"}
        };
        for (var station : stations) {
            var terminal = registrationTerminal(h, station[1], station[2]);
            var manufacturer = ResourceLocation.parse("cargoverse:" + station[0]);
            var data = cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get();
            var recipe = data.manufacturingForContainer(data.manufacturer(manufacturer)
                .orElseThrow().starterContainer()).orElseThrow();
            player.getInventory().clearContent();
            for (int cycle = 1; cycle <= 2; cycle++) {
                cn.or15.cargoverse.registration.PlayerRegistrationService.register(player, terminal);
                h.assertTrue(manufacturer.equals(profiles.licenseManufacturer(player.getUUID())), "Wrong signing manufacturer");
                h.assertTrue(profiles.manufacturerReputation(player.getUUID(), manufacturer) == 0,
                    "Registration granted reputation");
                int total = 0;
                for (var stack : player.getInventory().items) if (!stack.isEmpty()) {
                    h.assertTrue(recipe.id().equals(CargoBlueprints.recipe(stack)), "Unexpected reward or wrong blueprint");
                    total += stack.getCount();
                }
                h.assertTrue(total == cycle, "Expected exactly one new printed blueprint");
                cn.or15.cargoverse.registration.PlayerRegistrationService.register(player, terminal);
                int after = player.getInventory().items.stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
                h.assertTrue(after == total, "Duplicate active registration granted another blueprint");
                h.assertTrue(PlayerLicenseCancellationService.cancel(player), "Cancellation failed");
            }
        }
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_full_inventory")
    public static void fullInventoryDropsRegistrationBlueprint(GameTestHelper h) {
        var player = CargoBuilderGameTests.setup(h, Direction.NORTH).owner();
        PlayerLicenseCancellationService.cancel(player);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().items.size(); i++)
            player.getInventory().setItem(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 64));
        var terminal = registrationTerminal(h, "market/sky_station/skycity_market", "spl_logistics");
        cn.or15.cargoverse.registration.PlayerRegistrationService.register(player, terminal);
        var drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
            player.getBoundingBox().inflate(3), entity -> ResourceLocation.parse("cargoverse:spl/parcel_s")
                .equals(CargoBlueprints.recipe(entity.getItem())));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
            "Full inventory lost or duplicated the blueprint");
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "creative_registration")
    public static void creativeRegistrarCyclesManufacturersAndReplacesTheLicense(GameTestHelper h) {
        var level = h.getLevel();
        var player = CargoBuilderGameTests.setup(h, Direction.NORTH).owner();
        PlayerLicenseCancellationService.cancel(player);
        var profiles = PlayerShippingProfileSavedData.get(level);
        var pos = h.absolutePos(new BlockPos(5, 1, 5));
        var block = ModBlocks.CREATIVE_SHIPPING_REGISTRAR.get();
        level.setBlock(pos, block.defaultBlockState(), 3);
        h.assertTrue(LicenseRegistrationTerminalPlaceholderBlock.placeMissingParts(level, pos, Direction.NORTH),
            "Creative registrar parts did not assemble");
        var terminal = (LicenseRegistrationTerminalBlockEntity) level.getBlockEntity(pos);
        var buttons = terminal.worldUiTargetSnapshot();
        h.assertTrue(buttons.surface(LicenseRegistrationTerminalWorldUi.CONFIRM.buttonId()).isPresent()
                && buttons.surface(LicenseRegistrationTerminalWorldUi.RETURN.buttonId()).isEmpty()
                && !TradePointTerminalBindingService.recognizes(block.defaultBlockState())
                && !terminal.tradePointBound(),
            "Creative terminal requires a station or exposes the normal cancellation flow");
        var options = PlayerRegistrationService.creativeOptions();
        h.assertTrue(options.size() >= 8, "Built-in signing manufacturers are missing");
        var first = options.getFirst().manufacturer().id();
        var last = options.getLast().manufacturer().id();

        player.setGameMode(GameType.SURVIVAL);
        h.assertTrue(!terminal.changeTopLevelFunction(player, 1) && !terminal.enterSelectedFunction(player)
                && !profiles.isRegistered(player.getUUID()),
            "Survival player used the creative registration controls");

        player.setGameMode(GameType.CREATIVE);
        h.assertTrue(terminal.enterSelectedFunction(player)
                && first.equals(profiles.licenseManufacturer(player.getUUID())),
            "One press of OK did not issue the first manufacturer's license");
        profiles.setManufacturerReputation(player.getUUID(), first, 10);
        profiles.setLicenseExperience(player.getUUID(), 123);
        terminal.enterSelectedFunction(player);
        h.assertTrue(profiles.licenseExperience(player.getUUID()) == 123
                && profiles.manufacturerReputation(player.getUUID(), first) == 10,
            "Confirming the same manufacturer reset the existing license");
        h.assertTrue(terminal.changeTopLevelFunction(player, -1)
                && terminal.enterSelectedFunction(player)
                && last.equals(profiles.licenseManufacturer(player.getUUID()))
                && profiles.manufacturerReputation(player.getUUID(), first) == 0
                && profiles.licenseExperience(player.getUUID()) != 123,
            "Previous did not wrap or OK failed to replace the existing license");
        h.assertTrue(terminal.changeTopLevelFunction(player, 1)
                && terminal.enterSelectedFunction(player)
                && first.equals(profiles.licenseManufacturer(player.getUUID())),
            "Next did not wrap to the first manufacturer");
        h.succeed();
    }

    private static cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity registrationTerminal(
            GameTestHelper h, String definition, String registration) {
        String point = "starter-registration-" + UUID.randomUUID();
        TradePointEconomySavedData.get(h.getLevel()).registerTradePoint(point,
            new TradePointRegistration("cargoverse:" + definition,
                h.getLevel().dimension().location().toString(), new BlockPos(1000000, 80, 1000000),
                Map.of("registration_point", new TradePointModuleBinding(0, ResourceLocation.parse("cargoverse:" + registration)))));
        var terminal = new cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity(
            h.absolutePos(new BlockPos(5, 1, 5)), ModBlocks.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get().defaultBlockState());
        terminal.setLevel(h.getLevel());
        terminal.bindTradePointInstance(point);
        return terminal;
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "starter_no_print")
    public static void printersExcludeStartersAndRejectStaleSelections(GameTestHelper h) {
        var player = CargoBuilderGameTests.setup(h, Direction.NORTH).owner();
        var level = h.getLevel();
        String point = "starter-print-" + UUID.randomUUID();
        TradePointEconomySavedData.get(level).registerTradePoint(point,
            new TradePointRegistration("cargoverse:market/test_station/a", level.dimension().location().toString(),
                new BlockPos(1000000, 80, 1000000), Map.of(CargoManufacturingOfferService.MODULE_ID,
                    new TradePointModuleBinding(0, ResourceLocation.parse("cargoverse:market/test_station/all_containers")))));
        var offers = CargoManufacturingOfferService.catalog(level, point).offers();
        h.assertTrue(!offers.isEmpty() && offers.stream().noneMatch(o -> o.container().container().isStarter()),
            "Trade-point printer offered starter blueprints");
        var entries = cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu.catalog();
        h.assertTrue(!entries.isEmpty() && entries.stream().noneMatch(entry ->
            cn.or15.cargoverse.cargo.data.CargoDataReloadListener.INSTANCE.get().container(
                CargoManufacturingRecipes.INSTANCE.get(ResourceLocation.parse(entry.id())).container()).orElseThrow().isStarter()),
            "Operator printer offered starter blueprints");
        var pos = h.absolutePos(new BlockPos(4, 1, 4));
        level.setBlock(pos, ModBlocks.CARGO_BLUEPRINT_PRINTER.get().defaultBlockState(), 3);
        player.setPos(pos.getCenter());
        var menu = new cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu(1, player.getInventory(), pos,
            List.of(new cn.or15.cargoverse.menu.CargoBlueprintPrinterMenu.Entry(BASIC, "stale starter")));
        h.assertTrue(!menu.clickMenuButton(player, 1), "Server accepted a stale starter printer selection");
        h.succeed();
    }
}
