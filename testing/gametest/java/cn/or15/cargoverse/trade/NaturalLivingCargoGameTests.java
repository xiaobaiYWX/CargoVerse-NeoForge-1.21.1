package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.fluid.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.trade.resource.*;

import com.mojang.authlib.GameProfile;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class NaturalLivingCargoGameTests {
    private static ServerPlayer player(ServerLevel level, UUID id) {
        var player = FakePlayerFactory.get(level, new GameProfile(id, "LivingCourier"));
        var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(wallet, 1000);
        player.getInventory().setItem(0, wallet);
        PlayerShippingProfileSavedData.get(level)
                .register(
                        id,
                        "LivingCourier",
                        0,
                        "test",
                        ResourceLocation.parse("cargoverse:skyport"),
                        new RegistrationPointDefinition(
                                ResourceLocation.parse("test:living_registration"),
                                "Test",
                                "cargo",
                                "M"));
        return player;
    }

    private static CargoContainerInstance asset(ServerLevel level, UUID owner, BlockPos position) {
        var def =
                CargoDataReloadListener.INSTANCE
                        .get()
                        .container(ResourceLocation.parse("cargoverse:vbs/biopod_sd_m"))
                        .orElseThrow();
        var equipment =
                new CargoContainerSnapshot(
                        def.displayName(),
                        "",
                        def.template().toString(),
                        def.manufacturer().toString(),
                        "M",
                        2,
                        def.capacity(),
                        def.emptyMass(),
                        List.of("living"),
                        List.of(),
                        CurrencyService.DEFAULT_CURRENCY_ID,
                        0);
        var repo = CargoInstanceRepository.get(level);
        var asset =
                new CargoContainerInstance(
                        repo.allocateId(),
                        owner,
                        "living-test",
                        def.id().toString(),
                        equipment,
                        CargoLoad.EMPTY,
                        null,
                        "active",
                        "",
                        0,
                        0,
                        BlockPos.ZERO);
        asset =
                asset.withPhysical(
                        new CargoPhysicalState(
                                level.dimension().location().toString(),
                                "",
                                "",
                                -1,
                                "",
                                position,
                                1,
                                1,
                                1,
                                1));
        repo.save(asset);
        return asset;
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void naturalSpeciesQuotesTradeIndividualsAndRollback(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = CargoDataReloadListener.INSTANCE.get();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.setBlock(new BlockPos(1, 1, 1), ModBlocks.TRADE_POINT_INFORMATION_CABINET.get());
        var def =
                CargoDataReloadListener.INSTANCE
                        .snapshot()
                        .tradePoints()
                        .values()
                        .iterator()
                        .next();
        String point = "fluid-" + UUID.randomUUID();
        TradePointStructureInstanceSavedData.get(level)
                .register(
                        point,
                        def.id().toString(),
                        "test:natural_living",
                        level.dimension().location().toString(),
                        pos);
        ((TradePointInformationCabinetBlockEntity) level.getBlockEntity(pos))
                .bindTradePointRegistration(point, def.id().toString());
        var owner = player(level, UUID.randomUUID());
        var asset = asset(level, owner.getUUID(), helper.absolutePos(new BlockPos(2, 1, 2)));
        var id =
                new cn.or15.cargoverse.cargo.entity.LivingCargoIdentity(
                        ResourceLocation.parse("minecraft:sheep"));

        var saleTable =
                ResourceTableDefinition.fromJson(
                        ResourceLocation.parse("test:water_sale"),
                        com.google.gson.JsonParser.parseString(
                                        """
{"schema_version":3,"sales":[{"rule_id":"water","type":"living","entity":"minecraft:sheep","unit_price":5,"stock":{"initial":3,"capacity":10,"daily_restock":0}}],"acquisitions":[]}
""")
                                .getAsJsonObject());
        var economy = TradePointEconomySavedData.get(level);
        economy.put(TradePointState.initial(point, level.getGameTime(), def, saleTable.catalog()));
        var diagnostic =
                NaturalLivingCargoService.preview(
                        level, owner, null, point, asset, id, false, 2, false);
        helper.assertTrue(diagnostic.allowed(), "Natural living preview: " + diagnostic.reason());
        var career = PlayerCareerStatisticsSavedData.get(level);
        try (var fail = CargoTradeFaults.failAt("natural_living.career")) {
            helper.assertTrue(!CargoLoadingService.tryLoadAtTradePoint(
                    owner, point, asset.containerId(), id.key().toString(), 2).success(),
                "Injected failure committed the purchase");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        helper.assertTrue(career.statistics(owner.getUUID()).recentVisits().isEmpty(),
            "Failed purchase left a recent station record");
        helper.assertTrue(
                CargoLoadingService.tryLoadAtTradePoint(
                                owner, point, asset.containerId(), id.key().toString(), 2)
                        .success(),
                "Natural living loading failed");
        var arrived = CargoInstanceRepository.get(level).findById(asset.containerId());
        var nextLeg = PlayerShippingStyleSavedData.get(level)
            .completedLeg(owner.getUUID(), "test:other_point", arrived);
        helper.assertTrue(nextLeg != null && nextLeg.carriedItems() == 0
                && Math.abs(nextLeg.transportMass() - arrived.load().cargoMass()) < 1.0E-9,
            "The completed living-cargo leg should use mass without adding to the item count");
        var recent = career.statistics(owner.getUUID()).recentVisits();
        helper.assertTrue(recent.size() == 1 && recent.getFirst().tradePointId().equals(point)
            && recent.getFirst().position().equals(pos), "Purchase did not record the station");
        helper.assertTrue(
                TradePointInventoryService.outputUnits(level, point, id.key().toString()) == 1
                        && CurrencyService.availableValue(
                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                == 990,
                "Station stock or price not bucket-based");
        var buy =
                new TradePointResourceCatalog.AcquisitionEntry(
                        "sheep", id.key(), true, 2, 1, 3, 2, 0);
        economy.put(
                TradePointState.initial(
                        point,
                        level.getGameTime(),
                        def,
                        new TradePointResourceCatalog(List.of(), List.of(buy))));
        helper.assertTrue(
                CargoUnloaderTransactionService.tryUnload(owner, point, asset.containerId(), 1)
                        .success(),
                "Natural living unloading failed");
        recent = career.statistics(owner.getUUID()).recentVisits();
        helper.assertTrue(recent.size() == 1 && recent.getFirst().tradePointId().equals(point),
            "Repeated transactions added another entry for the same station");
        var statistics = career.statistics(owner.getUUID());
        helper.assertTrue(statistics.visitedTradePointCount() == 1
                && statistics.totalCargoPurchaseSpend() == 10 && statistics.totalRevenue() == 3
                && statistics.preferredTradePoint().amount() == 13,
            "The first purchase and sale did not contribute the correct station turnover");
        helper.assertTrue(
                PlayerShippingProfileSavedData.get(level).licenseExperience(owner.getUUID()) == 2
                        && CurrencyService.availableValue(
                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                == 993
                        && CargoInstanceRepository.get(level)
                                        .findById(asset.containerId())
                                        .load()
                                        .units()
                                == 1,
                "Experience/price did not use individual count");
        helper.assertTrue(TradePointAcquisitionLimit.acquiredToday(economy.currentState(point), id.key().toString()) == 1,
                "First individual did not count toward the station's daily quota");
        var repository = CargoInstanceRepository.get(level);
        var loaded = repository.findById(asset.containerId());
        var beforeMoney =
                CurrencyService.availableValue(owner, CurrencyService.DEFAULT_CURRENCY_ID);
        try (var fail = CargoTradeFaults.failAt("natural_living.asset")) {
            helper.assertTrue(
                    !CargoUnloaderTransactionService.tryUnload(owner, point, asset.containerId(), 1)
                            .success(),
                    "Injected failure committed sale");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        helper.assertTrue(
                repository.findById(asset.containerId()).equals(loaded)
                        && CurrencyService.availableValue(
                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                == beforeMoney,
                "Failed sale lost cargo or money");
        helper.assertTrue(TradePointAcquisitionLimit.acquiredToday(economy.currentState(point), id.key().toString()) == 1,
                "Failed individual sale used the daily quota");
        helper.assertTrue(
                CargoUnloaderTransactionService.tryUnload(owner, point, asset.containerId(), 1)
                        .success(),
                "Final individual sale failed");
        helper.assertTrue(
                !repository.findById(asset.containerId()).hasCargo(),
                "Final individual remained in cargo");
        helper.assertTrue(TradePointAcquisitionLimit.remainingNative(economy.currentState(point),
                        id.key().toString(), cn.or15.cargoverse.cargo.content.CargoMeasure.ENTITIES) == 0,
                "Final individual did not exhaust the station's quota");
        helper.succeed();
    }
}
