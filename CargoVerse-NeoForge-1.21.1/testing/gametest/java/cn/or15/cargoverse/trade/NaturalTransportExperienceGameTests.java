package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class NaturalTransportExperienceGameTests {
    private NaturalTransportExperienceGameTests() {}

    private static String station(GameTestHelper helper, BlockPos relative, boolean generated) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(relative);
        helper.setBlock(relative, ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState());
        var anchor = (TradePointInformationCabinetBlockEntity)level.getBlockEntity(pos);
        var definition = CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().stream()
            .filter(value -> value.initialProsperityLevel() < value.maxProsperityLevel())
            .findFirst().orElseThrow();
        String id = "xp-" + UUID.randomUUID();
        if (generated) TradePointStructureInstanceSavedData.get(level).register(id, definition.id().toString(),
            "test:generated_station", level.dimension().location().toString(), pos);
        anchor.bindTradePointRegistration(id, definition.id().toString());
        helper.assertTrue(TradePointRegistrationService.isActive(level, id), "Test station failed to register");
        return id;
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="natural_transport_experience")
    public static void exactQuotesValidateComponentsAndDoNotChangeTransport(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var key = ResourceLocation.parse("test:experience_quotes");
        var definitions = Map.<ResourceLocation, com.google.gson.JsonElement>of(key, JsonParser.parseString("""
            {"schema_version":3,"sales":[],"acquisitions":[
             {"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":9,
              "license_experience_per_item":2,"prosperity_experience_per_item":3},
             {"rule_id":"named_iron","item":"minecraft:iron_ingot",
              "components":{},"unit_price":15}]}
            """));
        definitions.get(key).getAsJsonObject().getAsJsonArray("acquisitions").get(1).getAsJsonObject()
            .getAsJsonObject("components").addProperty("minecraft:custom_name", new com.google.gson.Gson().toJson("Named"));
        var table = ResourceTables.fromJson(definitions, data).resolve(key).orElseThrow();
        var plain = ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT), helper.getLevel().registryAccess());
        var named = new ItemStack(Items.IRON_INGOT);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Named"));
        var variant = ItemCargoIdentity.capture(named, helper.getLevel().registryAccess());
        helper.assertTrue(table.acquisition(plain.key().toString()).orElseThrow().unitPrice() == 9,
            "Default item quote missing");
        helper.assertTrue(table.acquisition(variant.key().toString()).orElseThrow().unitPrice() == 15,
            "Component variant quote merged with default");
        helper.assertTrue(data.good(variant.key()).orElseThrow().identity().equals(variant), "Quote identity was not registered");
        helper.assertTrue(data.good(plain.key()).orElseThrow().transport().equals(data.good(variant.key()).orElseThrow().transport()),
            "Station quote changed the item's transport rules");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=40,batch="natural_transport_experience")
    public static void realNaturalUnloadAwardsAllDeliveredItemsAndRollsBackBothExperiences(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        String origin = station(helper, new BlockPos(1,1,1), true);
        String destination = station(helper, new BlockPos(5,1,1), true);
        String manual = station(helper, new BlockPos(1,1,5), false);
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "NaturalCourier"));
        var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(wallet, 1000);
        player.getInventory().setItem(0, wallet);
        var registration = new RegistrationPointDefinition(ResourceLocation.parse("test:registration"), "Test", "cargo", "S");
        PlayerShippingProfileSavedData.get(level).register(player.getUUID(), "NaturalCourier", 0, origin,
            ResourceLocation.parse("cargoverse:skyport"), registration);
        var data = CargoDataReloadListener.INSTANCE.get();
        var good = data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
        var containerDefinition = data.containers().stream().filter(value -> value.supports(good.cargoClass())).findFirst().orElseThrow();
        var equipment = new CargoContainerSnapshot("XP test", "", containerDefinition.template().toString(),
            containerDefinition.manufacturer().toString(), "S", 1, 512, 1, List.of(good.cargoClass().id()),
            List.of(), CurrencyService.DEFAULT_CURRENCY_ID, 0);
        var repository = CargoInstanceRepository.get(level);
        long id = repository.allocateId();
        var empty = new CargoContainerInstance(id, player.getUUID(), "xp-test", containerDefinition.id().toString(),
            equipment, CargoLoad.EMPTY, null, "active", "", 0, 0, BlockPos.ZERO);
        var pointData = TradePointEconomySavedData.get(level);
        var originConfig = TradePointDefinitionResolver.resolve(level, origin);
        var originCatalog = new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog(List.of(
            new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.SaleEntry(
                "iron", good.id(), true, 20, 100, 0, 1, 7)), List.of());
        pointData.put(TradePointState.initial(origin, level.getGameTime(), originConfig, originCatalog));
        var originBefore = TradePointDayProcessor.recoveredState(level, origin);
        repository.save(empty);
        helper.assertTrue(CargoLoadingService.tryLoadAtTradePoint(player, origin, id, good.id().toString(), 5).success(),
            "Natural-origin purchase failed");
        helper.assertTrue(PlayerShippingProfileSavedData.get(level).licenseExperience(player.getUUID()) == 0
            && TradePointDayProcessor.recoveredState(level, origin).prosperityExperience() == originBefore.prosperityExperience(),
            "Departure awarded transport experience before delivery");
        helper.assertTrue(CargoLoadingService.addCargoAsAdmin(level, id, good.id().toString(), 3).success(),
            "Administrator cargo append failed");
        var mixed = repository.findById(id);
        long departureWallet = CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID);
        var config = TradePointDefinitionResolver.resolve(level, destination);
        var offer = new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.AcquisitionEntry(
            "iron", good.id(), false, 0, 1, 2, 2, 3);
        var catalog = new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog(List.of(), List.of(offer));
        pointData.put(TradePointState.initial(destination, level.getGameTime(), config, catalog));
        var before = TradePointDayProcessor.recoveredState(level, destination);
        var licenses = PlayerShippingProfileSavedData.get(level);
        int oldLicense = licenses.licenseExperience(player.getUUID());
        var award = NaturalTransportExperienceService.quote(level, destination, mixed.load(), 8*64, offer);
        helper.assertTrue(award.eligibleUnits() == 8 && award.licenseExperience() == 16,
            "Natural destination did not award all delivered items");
        int manualQuantity = 5 * mixed.load().content().measure().transferStep();
        helper.assertTrue(NaturalTransportExperienceService.quote(level, manual, mixed.load(), manualQuantity, offer)
                .equals(new NaturalTransportExperienceService.Award(5, 10)),
            "Manually placed natural station did not award configured experience");
        for (String checkpoint : List.of("unload.trade_recorded", "unload.license_recorded")) {
            try (var failure = CargoTradeFaults.failAt(checkpoint)) {
                helper.assertTrue(!CargoUnloaderTransactionService.tryUnload(player, destination, id, 8).success(),
                    "Injected unload failure succeeded");
            }
            helper.assertTrue(repository.findById(id).load().equals(mixed.load()), "Rollback lost exact cargo");
            helper.assertTrue(licenses.licenseExperience(player.getUUID()) == oldLicense
                && TradePointDayProcessor.recoveredState(level, destination).equals(before), "Rollback retained experience");
            helper.assertTrue(CurrencyService.availableValue(player, CurrencyService.DEFAULT_CURRENCY_ID) == departureWallet,
                "Rollback retained payout");
        }
        helper.assertTrue(CargoUnloaderTransactionService.tryUnload(player, destination, id, 3).success(), "Natural unload failed");
        helper.assertTrue(licenses.licenseExperience(player.getUUID()) == oldLicense + 6, "License XP differs from eligible delivery");
        var after = TradePointDayProcessor.recoveredState(level, destination);
        helper.assertTrue(after.prosperityLevel() == before.prosperityLevel() && after.supply().equals(before.supply()),
            "Regular acquisition changed the station supply stage");
        helper.assertTrue(CargoUnloaderTransactionService.tryUnload(player, destination, id, 5).success(), "Second unload failed");
        helper.assertTrue(licenses.licenseExperience(player.getUUID()) == oldLicense + 16,
            "Appended items did not receive destination experience");
        helper.assertTrue(!repository.findById(id).hasCargo(), "Cargo remained after complete delivery");
        helper.assertTrue(!CargoUnloaderTransactionService.tryUnload(player, destination, id, 1).success(),
            "Empty container could claim experience twice");
        helper.succeed();
    }

    @GameTest(template="rail_empty",timeoutTicks=50,batch="natural_transport_experience")
    public static void playerWarehouseRoutesAwardOnlyAtNaturalDestination(GameTestHelper helper) {
        var setup = cn.or15.cargoverse.playertrade.PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        String destination = station(helper, new BlockPos(7,1,6), true);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.connect(setup.receiver(), setup.core()), "Player warehouse setup failed");
            var core = setup.core();
            var bank = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(bank, 1000);
            core.installSettlementUnit(bank);
            var player = FakePlayerFactory.get(level, new GameProfile(core.ownerId(), "WarehouseCourier"));
            var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
            VoidSettlementUnitItem.setBalance(wallet, 1000);
            player.getInventory().setItem(0, wallet);
            var registration = new RegistrationPointDefinition(ResourceLocation.parse("test:warehouse_registration"),
                "Test", "cargo", "S");
            PlayerShippingProfileSavedData.get(level).register(player.getUUID(), "WarehouseCourier", 0, destination,
                ResourceLocation.parse("cargoverse:skyport"), registration);
            var licenses = PlayerShippingProfileSavedData.get(level);
            int previous = licenses.licenseExperience(player.getUUID());
            var data = CargoDataReloadListener.INSTANCE.get();
            var good = data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
            var definition = data.containers().stream().filter(value -> value.supports(good.cargoClass())).findFirst().orElseThrow();
            var equipment = new CargoContainerSnapshot("Round trip", "", definition.template().toString(),
                definition.manufacturer().toString(), "S", 1, 100, 1, List.of(good.cargoClass().id()),
                List.of(), CurrencyService.DEFAULT_CURRENCY_ID, 0);
            var repository = CargoInstanceRepository.get(level);
            long id = repository.allocateId();
            var empty = new CargoContainerInstance(id, player.getUUID(), "warehouse-xp", definition.id().toString(),
                equipment, CargoLoad.EMPTY, null, "active", "", 0, 0, BlockPos.ZERO);
            var natural = CargoLoadAssembler.append(level, empty, definition, good, 5, CurrencyService.DEFAULT_CURRENCY_ID, 0,
                level.getGameTime());
            repository.save(natural);
            var inventory = setup.vault().getInventoryOfBlock();
            var incoming = new PlayerTradeTransactionService.Preview(natural, good.id().toString(), 5, 100, 0, 1, 0, true, "");
            helper.assertTrue(PlayerTradeTransactionService.unload(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), incoming, 5).success(),
                "Natural-to-player delivery failed");
            helper.assertTrue(licenses.licenseExperience(player.getUUID()) == previous && !repository.findById(id).hasCargo(),
                "Natural-to-player delivery awarded experience or retained source cargo");
            helper.assertTrue(inventory.getStackInSlot(0).getCount() == 5, "Player vault did not receive exact items");
            var outgoing = new PlayerTradeTransactionService.Preview(repository.findById(id), good.id().toString(),
                0, 100, 5, 1, 0, true, "");
            helper.assertTrue(PlayerTradeTransactionService.load(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), outgoing, 5).success(),
                "Player-to-natural departure failed");
            var reloaded = repository.findById(id);
            var offer = new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.AcquisitionEntry(
                "iron", good.id(), false, 0, 1, 0, 640, 640);
            helper.assertTrue(NaturalTransportExperienceService.quote(level, destination, reloaded.load(), 5, offer)
                .equals(new NaturalTransportExperienceService.Award(5/64D, 50)),
                "Player-to-natural preview did not award destination experience");
            var secondDelivery = new PlayerTradeTransactionService.Preview(reloaded, good.id().toString(), 5, 100, 0, 1, 0, true, "");
            helper.assertTrue(PlayerTradeTransactionService.unload(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), secondDelivery, 5).success(),
                "Player-to-player delivery failed");
            helper.assertTrue(licenses.licenseExperience(player.getUUID()) == previous, "Player route changed license experience");
            var finalOutgoing = new PlayerTradeTransactionService.Preview(repository.findById(id), good.id().toString(),
                0, 100, 5, 1, 0, true, "");
            helper.assertTrue(PlayerTradeTransactionService.load(player, level, core, cn.or15.cargoverse.playertrade.PlayerTradeLogisticsTestFixture.inventory(core), finalOutgoing, 5).success(),
                "Second player departure failed");
            var config = TradePointDefinitionResolver.resolve(level, destination);
            var catalog = new cn.or15.cargoverse.trade.resource.TradePointResourceCatalog(List.of(), List.of(offer));
            var points = TradePointEconomySavedData.get(level);
            points.put(TradePointState.initial(destination, level.getGameTime(), config, catalog));
            var before = TradePointDayProcessor.recoveredState(level, destination);
            var delivery = CargoUnloaderTransactionService.tryUnload(player, destination, id, 5);
            helper.assertTrue(delivery.success(), "Player-to-natural delivery failed: " + delivery.message().getString());
            helper.assertTrue(licenses.licenseExperience(player.getUUID()) == previous + 50,
                "Player-to-natural delivery did not award license experience");
            var after = TradePointDayProcessor.recoveredState(level, destination);
            helper.assertTrue(after.prosperityLevel() == before.prosperityLevel() && after.supply().equals(before.supply()),
                "Regular player-to-natural delivery changed the station supply stage");
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty",timeoutTicks=30,batch="shipping_cost_radar")
    public static void shippingRadarUsesPaidUnitCostAndPersistsFractionalAverages(GameTestHelper helper) {
        var level = helper.getLevel();
        var playerId = UUID.randomUUID();
        var registration = new RegistrationPointDefinition(ResourceLocation.parse("test:cost_registration"),
            "Test", "cargo", "S");
        PlayerShippingProfileSavedData.get(level).register(playerId, "CostCourier", 0, "cost-origin",
            ResourceLocation.parse("cargoverse:skyport"), registration);
        var data = CargoDataReloadListener.INSTANCE.get();
        var good = data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
        var definition = data.containers().stream().filter(value -> value.supports(good.cargoClass())).findFirst().orElseThrow();
        var equipment = new CargoContainerSnapshot("Cost test", "", definition.template().toString(),
            definition.manufacturer().toString(), "S", 1, 100, 1, List.of(good.cargoClass().id()),
            List.of(), CurrencyService.DEFAULT_CURRENCY_ID, 0);
        var empty = new CargoContainerInstance(987654321, playerId, "cost-test", definition.id().toString(),
            equipment, CargoLoad.EMPTY, null, "active", "", 0, 0, BlockPos.ZERO);
        var loaded = CargoLoadAssembler.append(level, empty, definition, good, 4, CurrencyService.DEFAULT_CURRENCY_ID,
            39, level.getGameTime());
        var style = new PlayerShippingStyleSavedData();
        style.recordPortMutation(level, playerId, "cost-origin", empty, loaded);
        var pending = style.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
        helper.assertTrue(Math.abs(pending.getList("PendingLegs", net.minecraft.nbt.Tag.TAG_COMPOUND)
            .getCompound(0).getDouble("UnitValue") - 9.75) < 1E-9, "Departure unit cost was rounded or zeroed");
        var resumed = PlayerShippingStyleSavedData.load(pending, level.registryAccess());
        var leg = resumed.completedLeg(playerId, "cost-destination", loaded);
        helper.assertTrue(leg != null && leg.carriedItems() == 4
                && Math.abs(leg.transportMass() - loaded.load().cargoMass()) < 1.0E-9,
            "The completed item leg did not use native item count and departure mass");
        resumed.recordPortMutation(level, playerId, "cost-destination", loaded, empty);
        var radarConfig = new cn.or15.cargoverse.player.PlayerProfileDefinition.RadarChart(
            100, 1, Map.of("S", 1.0), 20, 8, 6);
        var radar = resumed.radarData(playerId, radarConfig);
        helper.assertTrue(radar.available() && Math.abs(radar.cargoValue() - 9.75 / 29.75) < 1E-9,
            "Cargo-value radar still used a global price or zero placeholder");
        var restored = PlayerShippingStyleSavedData.load(
            resumed.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(restored.radarData(playerId, radarConfig).equals(radar),
            "Saved completed history lost fractional departure value");
        helper.succeed();
    }
}
