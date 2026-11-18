package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.fluid.*;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.trade.resource.*;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.*;

import java.util.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class NativeFluidTransportGameTests {
    private static ServerPlayer player(ServerLevel level, UUID id) {
        var player = FakePlayerFactory.get(level, new GameProfile(id, "FluidCourier"));
        var wallet = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(wallet, 1000);
        player.getInventory().setItem(0, wallet);
        PlayerShippingProfileSavedData.get(level)
                .register(
                        id,
                        "FluidCourier",
                        0,
                        "test",
                        ResourceLocation.parse("cargoverse:skyport"),
                        new RegistrationPointDefinition(
                                ResourceLocation.parse("test:fluid_registration"),
                                "Test",
                                "cargo",
                                "M",
                                List.of(),
                                0));
        return player;
    }

    private static CargoContainerInstance asset(ServerLevel level, UUID owner) {
        var def =
                CargoDataReloadListener.INSTANCE
                        .get()
                        .container(ResourceLocation.parse("cargoverse:hec/boreas_hd_m"))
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
                        List.of("liquid"),
                        List.of(),
                        CurrencyService.DEFAULT_CURRENCY_ID,
                        0);
        var repo = CargoInstanceRepository.get(level);
        var asset =
                new CargoContainerInstance(
                        repo.allocateId(),
                        owner,
                        "fluid-test",
                        def.id().toString(),
                        equipment,
                        CargoLoad.EMPTY,
                        null,
                        "active",
                        "",
                        0,
                        0,
                        BlockPos.ZERO);
        repo.save(asset);
        return asset;
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "fluid_boundaries")
    public static void nativeBucketsAndContainerMediumStayExplicit(GameTestHelper helper) {
        var level = helper.getLevel();
        var bucket =
                net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(
                                new ItemStack(net.minecraft.world.item.Items.LAVA_BUCKET))
                        .orElseThrow();
        var identity = FluidCargoIdentity.capture(bucket, level.registryAccess());
        helper.assertTrue(
                bucket.getAmount() == 1000 && identity.kind() == CargoKind.LIQUID,
                "Bucket did not expose native lava");
        var box = asset(level, UUID.randomUUID());
        var water =
                FluidCargoIdentity.capture(new FluidStack(Fluids.WATER, 1), level.registryAccess());
        var waterBox = FluidCargoService.append(level, box, water, 1000, 0);
        helper.assertTrue(waterBox.load().units() == 1000, "Boreas rejected an ordinary liquid");
        boolean mixed = false;
        try {
            FluidCargoService.append(level, waterBox, identity, 1000, 0);
        } catch (IllegalArgumentException expected) {
            mixed = true;
        }
        helper.assertTrue(mixed, "Different Fluid IDs were mixed after merging transport media");
        var definition =
                CargoDataReloadListener.INSTANCE
                        .get()
                        .container(ResourceLocation.parse("cargoverse:spl/cistern_sd_m"))
                        .orElseThrow();
        var liquid =
                new CargoContainerSnapshot(
                        definition.displayName(),
                        "",
                        definition.template().toString(),
                        definition.manufacturer().toString(),
                        "M",
                        2,
                        definition.capacity(),
                        definition.emptyMass(),
                        List.of("liquid"),
                        List.of(),
                        CurrencyService.DEFAULT_CURRENCY_ID,
                        0);
        var rules = CargoDataReloadListener.INSTANCE.get().fluidTransport(identity.fluidId());
        helper.assertTrue(
                FluidCargoLoad.load(identity, 1000, rules, liquid, 0).amount() == 1000,
                "Ordinary liquid container rejected a native fluid");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "fluid_codec")
    public static void fluidComponentsFrozenMassAndRemaindersRoundTrip(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var fluid : List.of(Fluids.WATER, Fluids.LAVA)) {
        var sample = new FluidStack(fluid, 1300);
        sample.set(DataComponents.CUSTOM_NAME, Component.literal("Fluid variant"));
        var id = FluidCargoIdentity.capture(sample, level.registryAccess());
        var asset = asset(level, UUID.randomUUID());
        var loaded = FluidCargoService.append(level, asset, id, 1300, 13);
        var raw = CargoContentCodec.encode(loaded.load().content());
        var decoded = (FluidCargoLoad) CargoContentCodec.decode(raw, level.registryAccess());
        helper.assertTrue(
                decoded.kind() == CargoKind.LIQUID
                        && decoded.identity().key().toString().startsWith("cargoverse:liquid/")
                        && decoded.amount() == 1300
                        && Math.abs(decoded.cargoMass() - (fluid == Fluids.WATER ? 1.3 : 2.0)) < 1e-9
                        && FluidStack.isSameFluidSameComponents(
                                decoded.identity().restore(level.registryAccess()), sample),
                "Fluid variant/mass lost on reload");
        helper.assertTrue(
                CargoLoadMutation.remove(loaded.load(), 1000).units() == 300,
                "Remainder rounded away");
        raw.getCompound("Data").putInt("Amount", 0);
        boolean rejected = false;
        try {
            CargoContentCodec.decode(raw, level.registryAccess());
        } catch (RuntimeException expected) {
            rejected = true;
        }
        helper.assertTrue(rejected, "Malformed fluid silently became empty cargo");
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 55, batch = "fluid_tank_commit")
    public static void nativeTanksPublicMoneyAndRollbackRemainAtomic(GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var core = setup.core();
        var tankPos = helper.absolutePos(new BlockPos(10, 1, 10));
        level.setBlock(tankPos, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var receiverPos = tankPos.north();
        level.setBlock(
                receiverPos,
                ModBlocks.LOGISTICS_TUNNEL_ENTRANCE
                        .get()
                        .defaultBlockState()
                        .setValue(LogisticsTunnelEntranceBlock.FACING, Direction.NORTH),
                Block.UPDATE_ALL);
        helper.runAfterDelay(
                5,
                () -> {
                    var receiver =
                            (LogisticsTunnelEntranceBlockEntity) level.getBlockEntity(receiverPos);
                    helper.assertTrue(
                            PlayerTradeLogisticsTestFixture.connect(receiver, core),
                            "Tank receiver did not connect");
                    var tank =
                            ((FluidTankBlockEntity) level.getBlockEntity(tankPos))
                                    .getTankInventory();
                    tank.setFluid(new FluidStack(Fluids.LAVA, 2300));
                    var owner = player(level, core.ownerId());
                    var context=new PlayerTradeContext(PlayerTradeLogisticsTestFixture.inventory(core),core);
                    helper.assertTrue(
                            PlayerWarehouseType.LIQUID.connected(context.inventory().connectedWarehouses()),
                            "Shared tank connection did not expose the liquid page");
                    helper.assertTrue(
                            context.inventory().fluidWarehouseRows().stream()
                                    .allMatch(
                                            row ->
                                                    CargoSelectors.kind(row.cargoGoodId())
                                                            == CargoKind.LIQUID),
                            "Fluid did not use the liquid identity");
                    var bank = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
                    VoidSettlementUnitItem.setBalance(bank, 1000);
                    core.installSettlementUnit(bank);
                    var id =
                            FluidCargoIdentity.capture(
                                    new FluidStack(Fluids.LAVA, 1), level.registryAccess());
                    var key = id.key().toString();
                    context.inventory().configureListingOffer(key, true, 7, true);
                    context.inventory().configureListingOffer(key, false, 3, true);
                    var asset = asset(level, owner.getUUID());
                    var p =
                            FluidCargoService.preview(
                                    level, owner, context, "", asset, id, false, 3, false);
                    helper.assertTrue(
                            p.allowed() && p.amount() == 2300 && p.price() == 17,
                            "Fractional warehouse stock rounded up or priced per mB: " + p);
                    helper.assertTrue(
                            FluidCargoService.commit(level, owner, context, "", p, false, false),
                            "Public liquid load failed");
                    var loaded = CargoInstanceRepository.get(level).findById(asset.containerId());
                    helper.assertTrue(
                            tank.getFluidAmount() == 0
                                    && loaded.load().units() == 2300
                                    && core.walletBalance() == 1017
                                    && CurrencyService.availableValue(
                                                    owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                            == 983,
                            "Native stock/cargo/money diverged");
                    var zero =
                            FluidCargoService.preview(
                                    level, owner, context, "", loaded, id, false, 1, false);
                    helper.assertTrue(
                            !zero.allowed()
                                    && !FluidCargoService.commit(
                                            level, owner, context, "", zero, false, false)
                                    && tank.getFluidAmount() == 0,
                            "Empty tank was sold");
                    var unload =
                            FluidCargoService.preview(
                                    level, owner, context, "", loaded, id, true, 1, false);
                    for (String checkpoint : List.of("fluid.asset", "fluid.point_statistics")) {
                        try (var failure = CargoTradeFaults.failAt(checkpoint)) {
                            helper.assertTrue(
                                    !FluidCargoService.commit(
                                            level, owner, context, "", unload, true, false),
                                    "Injected failure succeeded");
                        } catch (Exception error) {
                            throw new RuntimeException(error);
                        }
                        helper.assertTrue(
                                tank.getFluidAmount() == 0
                                        && CargoInstanceRepository.get(level)
                                                        .findById(asset.containerId())
                                                        .load()
                                                        .units()
                                                == 2300
                                        && core.walletBalance() == 1017
                                        && CurrencyService.availableValue(
                                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                                == 983,
                                "Rollback lost fluid or money");
                    }
                    helper.assertTrue(
                            FluidCargoService.commit(level, owner, context, "", unload, true, false)
                                    && tank.getFluidAmount() == 1000,
                            "Unload did not return exact fluid");
                    var saved = context.inventory().save();
                    context.inventory().load(saved, level.registryAccess());
                    helper.assertTrue(
                            context.inventory().listing(key).salePrice() == 7
                                    && context.inventory().listing(key).purchasePrice() == 3,
                            "Fluid quotations were not persisted");
                    tank.setFluid(new FluidStack(Fluids.WATER, tank.getCapacity()));
                    core.refreshVaultStock();
                    var current = CargoInstanceRepository.get(level).findById(asset.containerId());
                    helper.assertTrue(
                            !FluidCargoService.preview(
                                            level, owner, context, "", current, id, true, 1, false)
                                    .allowed(),
                            "Wrong/full tank accepted lava");
                    helper.succeed();
                });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "fluid_natural")
    public static void naturalQuotesLoadAndAwardExperiencePerBucketNotPerMb(GameTestHelper helper) {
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
                        "test:natural_liquid",
                        level.dimension().location().toString(),
                        pos);
        ((TradePointInformationCabinetBlockEntity) level.getBlockEntity(pos))
                .bindTradePointRegistration(point, def.id().toString());
        var owner = player(level, UUID.randomUUID());
        var asset = asset(level, owner.getUUID());
        var id = FluidCargoIdentity.capture(new FluidStack(Fluids.LAVA, 1), level.registryAccess());
        data.registerFluid(id);
        var saleTable =
                ResourceTableDefinition.fromJson(
                        ResourceLocation.parse("test:water_sale"),
                        com.google.gson.JsonParser.parseString(
                                        """
{"schema_version":3,"sales":[{"rule_id":"water","type":"liquid","fluid":"minecraft:lava","unit_price":5,"stock":{"initial":3,"capacity":10,"daily_restock":0}}],"acquisitions":[]}
""")
                                .getAsJsonObject());
        var economy = TradePointEconomySavedData.get(level);
        economy.put(TradePointState.initial(point, level.getGameTime(), def, saleTable.catalog()));
        helper.assertTrue(
                CargoLoadingService.tryLoadAtTradePoint(
                                owner, point, asset.containerId(), id.key().toString(), 2)
                        .success(),
                "Natural fluid loading failed");
        helper.assertTrue(
                TradePointInventoryService.outputUnits(level, point, id.key().toString()) == 1
                        && CurrencyService.availableValue(
                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                == 990,
                "Station stock or price not bucket-based");
        var buy =
                new TradePointResourceCatalog.AcquisitionEntry(
                        "water", id.key(), false, 0, 1, 3, 2, 3);
        economy.put(
                TradePointState.initial(
                        point,
                        level.getGameTime(),
                        def,
                        new TradePointResourceCatalog(List.of(), List.of(buy))));
        helper.assertTrue(
                CargoUnloaderTransactionService.tryUnload(owner, point, asset.containerId(), 1)
                        .success(),
                "Natural fluid unloading failed");
        helper.assertTrue(
                CargoShippingLicenseSavedData.get(level).getExperience(owner.getUUID()) == 2
                        && CurrencyService.availableValue(
                                        owner, CurrencyService.DEFAULT_CURRENCY_ID)
                                == 993
                        && CargoInstanceRepository.get(level)
                                        .findById(asset.containerId())
                                        .load()
                                        .units()
                                == 1000,
                "Experience/price multiplied by native mB instead of buckets");
        var loaded = CargoInstanceRepository.get(level).findById(asset.containerId());
        CargoInstanceRepository.get(level)
                .save(loaded.withLoad(CargoLoadMutation.remove(loaded.load(), 700)));
        helper.assertTrue(
                CargoUnloaderTransactionService.tryUnload(owner, point, asset.containerId(), 1)
                        .success(),
                "Public sub-bucket tail sale failed");
        helper.assertTrue(
                CurrencyService.availableValue(owner, CurrencyService.DEFAULT_CURRENCY_ID) == 994
                        && CargoShippingLicenseSavedData.get(level).getExperience(owner.getUUID())
                                == 2
                        && !CargoInstanceRepository.get(level)
                                .findById(asset.containerId())
                                .hasCargo(),
                "Tail money was not rounded up, experience not rounded down, or native tail"
                    + " remained");
        helper.succeed();
    }

    private NativeFluidTransportGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 70, batch = "fluid_terminal_confirmation")
    public static void publicTerminalConfirmationAndManagementUseFluidRouting(
            GameTestHelper helper) {
        var setup = PlayerTradeVaultGameTests.setup(helper);
        var level = helper.getLevel();
        var core = setup.core();
        CargoTransferConfirmationGameTests.bindArea(helper, core, false, new BlockPos(8, 1, 1));
        CargoTransferConfirmationGameTests.bindArea(helper, core, true, new BlockPos(8, 1, 9));
        var tankPos = helper.absolutePos(new BlockPos(12, 1, 12));
        level.setBlock(tankPos, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var receiverPos = tankPos.north();
        level.setBlock(
                receiverPos,
                ModBlocks.LOGISTICS_TUNNEL_ENTRANCE
                        .get()
                        .defaultBlockState()
                        .setValue(LogisticsTunnelEntranceBlock.FACING, Direction.NORTH),
                Block.UPDATE_ALL);
        var managerPos = helper.absolutePos(new BlockPos(1, 1, 18));
        var block = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(managerPos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, managerPos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var manager = (PlayerTradePointAuxiliaryBlockEntity) level.getBlockEntity(managerPos);
        var managementCorner = manager.markerGroundPosition();
        for (var pos :
                List.of(
                        managementCorner.west(4),
                        managementCorner.north(4),
                        managementCorner.west(4).north(4)))
            level.setBlock(
                    pos,
                    ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(),
                    Block.UPDATE_ALL);
        helper.assertTrue(
                PlayerTradeAreaFormationService.form(level, managerPos)
                        == PlayerTradeAreaFormationService.Result.SUCCESS,
                "Management area did not form");
        var waterPos = helper.absolutePos(new BlockPos(14, 1, 10));
        level.setBlock(waterPos, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        var waterReceiver = waterPos.north();
        level.setBlock(
                waterReceiver,
                ModBlocks.LOGISTICS_TUNNEL_ENTRANCE
                        .get()
                        .defaultBlockState()
                        .setValue(LogisticsTunnelEntranceBlock.FACING, Direction.NORTH),
                Block.UPDATE_ALL);
        helper.assertTrue(
                PlayerTradeLogisticsTestFixture.connect(manager, core),
                "Warehouse terminal did not connect");
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(
                            PlayerTradeLogisticsTestFixture.connect(
                                    level.getBlockEntity(receiverPos), core),
                            "Tank did not connect");
                    var tank =
                            ((FluidTankBlockEntity) level.getBlockEntity(tankPos))
                                    .getTankInventory();
                    tank.setFluid(new FluidStack(Fluids.LAVA, 5300));
                    var owner = player(level, core.ownerId());
                    var bank = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
                    VoidSettlementUnitItem.setBalance(bank, 1000);
                    core.installSettlementUnit(bank);
                    core.isAvailable();
                    helper.assertTrue(
                            PlayerTradeLogisticsTestFixture.connect(
                                    level.getBlockEntity(waterReceiver), core),
                            "Second fluid tank did not join the shared pool");
                    ((FluidTankBlockEntity) level.getBlockEntity(waterPos))
                            .getTankInventory()
                            .setFluid(new FluidStack(Fluids.WATER, 2100));
                    // Topology edits suspend affected paths until the budgeted rebuild confirms
                    // them.
                    helper.runAfterDelay(
                            5,
                            () -> {
                                core.refreshVaultStock();
                                owner.setPos(managerPos.getCenter());
                                var menu =
                                        new cn.or15.cargoverse.menu.PlayerTradeInventoryMenu(
                                                71, owner.getInventory(), manager);
                                menu.selectWarehouse(owner, PlayerWarehouseType.LIQUID);
                                var rows = manager.inventory().fluidWarehouseRows();
                                helper.assertTrue(
                                        menu.warehouseType() == PlayerWarehouseType.LIQUID
                                                && rows.size() == 2
                                                && rows.stream()
                                                        .allMatch(
                                                                row ->
                                                                        CargoSelectors.kind(
                                                                                        row
                                                                                                .cargoGoodId())
                                                                                == CargoKind.LIQUID)
                                                && rows.stream()
                                                        .anyMatch(
                                                                row ->
                                                                        row.cargoGoodId()
                                                                                        .equals(
                                                                                                "cargoverse:liquid/minecraft/lava")
                                                                                && row.units()
                                                                                        == 5300)
                                                && rows.stream()
                                                        .anyMatch(
                                                                row ->
                                                                        row.cargoGoodId()
                                                                                        .equals(
                                                                                                "cargoverse:liquid/minecraft/water")
                                                                                && row.units()
                                                                                        == 2100),
                                        "Unified liquid page did not expose both exact native"
                                            + " fluids: rows="+rows+", links="+cn.or15.cargoverse.playertrade.TunnelStorageLinks.get(level).entrances(level,managerPos,manager.inventory().id()).stream().map(e->e.getBlockPos()+"->"+e.storagePosition()).toList());
                                helper.assertTrue(
                                        PlayerTradeStorageAccess.resolve(
                                                                level,
                                                                manager.getBlockPos(),
                                                                PlayerWarehouseType.LIQUID)
                                                        .size()
                                                == 2,
                                        "Unified fluids did not share the native tank pool");
                                String key = "cargoverse:liquid/minecraft/lava";
                                manager.inventory().configureListingOffer(key, true, 7, true);
                                manager.inventory().configureListingOffer(key, false, 3, true);
                                var loader =
                                        (PlayerCargoTerminalBlockEntity)
                                                level.getBlockEntity(
                                                        core.componentPosition(
                                                                PlayerTradePointComponentType
                                                                        .LOADER));
                                var unloader =
                                        (PlayerCargoTerminalBlockEntity)
                                                level.getBlockEntity(
                                                        core.componentPosition(
                                                                PlayerTradePointComponentType
                                                                        .UNLOADER));
                                loader.inventory().connectedWarehouses();unloader.inventory().connectedWarehouses();
                                PlayerTradeLogisticsNetwork.get(level).tick(level);
                                helper.assertTrue(loader.inventory().fluidWarehouseRows().stream().anyMatch(row->row.cargoGoodId().equals(key)&&row.units()>0),"Loader local tank view: "+loader.inventory().fluidWarehouseRows()+", "+PlayerTradeLogisticsNetwork.get(level).diagnostics(level));
                                loader.inventory().configureListingOffer(key,true,7,true);
                                unloader.inventory().configureListingOffer(key,false,3,true);
                                var asset = asset(level, owner.getUUID());
                                var repo = CargoInstanceRepository.get(level);
                                var physical =
                                        new CargoPhysicalState(
                                                level.dimension().location().toString(),
                                                "",
                                                "",
                                                -1,
                                                "",
                                                helper.absolutePos(new BlockPos(10, 1, 3)),
                                                1,
                                                1,
                                                1,
                                                1);
                                repo.save(asset.withPhysical(physical));
                                owner.setPos(loader.getBlockPos().getCenter());
                                loader.setRequestedUnits(2);
                                helper.assertTrue(
                                        loader.executeTransaction(owner),
                                        "Fluid loader did not open confirmation");
                                var token = CargoTransferTestAccess.pendingToken(owner);
                                helper.assertTrue(
                                        token != null
                                                && !repo.findById(asset.containerId()).hasCargo()
                                                && tank.getFluidAmount() == 5300,
                                        "Preview moved fluid");
                                CargoTransferOrderService.confirm(
                                        owner, loader.getBlockPos(), token);
                                var loaded = repo.findById(asset.containerId());
                                helper.assertTrue(
                                        loaded.load().units() == 2000
                                                && tank.getFluidAmount() == 3300,
                                        "Confirmed load did not use native mB");
                                CargoTransferOrderService.confirm(
                                        owner, loader.getBlockPos(), token);
                                helper.assertTrue(
                                        tank.getFluidAmount() == 3300,
                                        "Replayed confirmation extracted twice");
                                repo.save(
                                        loaded.withPhysical(
                                                new CargoPhysicalState(
                                                        level.dimension().location().toString(),
                                                        "",
                                                        "",
                                                        -1,
                                                        "",
                                                        helper.absolutePos(new BlockPos(10, 1, 11)),
                                                        1,
                                                        1,
                                                        1,
                                                        1)));
                                owner.setPos(unloader.getBlockPos().getCenter());
                                unloader.setRequestedUnits(1);
                                helper.assertTrue(
                                        unloader.executeTransaction(owner),
                                        "Fluid unloader did not open confirmation");
                                token = CargoTransferTestAccess.pendingToken(owner);
                                helper.assertTrue(token != null, "Missing unload token");
                                CargoTransferOrderService.confirm(
                                        owner, unloader.getBlockPos(), token);
                                helper.assertTrue(
                                        repo.findById(asset.containerId()).load().units() == 1000
                                                && tank.getFluidAmount() == 4300,
                                        "Unloader still routed fluid through item service");
                                repo.save(
                                        repo.findById(asset.containerId())
                                                .withPhysical(
                                                        new CargoPhysicalState(
                                                                level.dimension()
                                                                        .location()
                                                                        .toString(),
                                                                "",
                                                                "",
                                                                -1,
                                                                "",
                                                                managementCorner.west(2).north(2),
                                                                1,
                                                                1,
                                                                1,
                                                                1)));
                                owner.setPos(managerPos.getCenter());
                                helper.assertTrue(
                                        manager.selectWarehouse(owner, PlayerWarehouseType.LIQUID)
                                                && manager.toggleWarehouseMode(owner),
                                        "Fluid management mode not editable");
                                // Explicit views no longer prewarm paths; a later commit gets a fresh shared work budget.
                                helper.runAfterDelay(1,()->{
                                    helper.assertTrue(manager.executeWarehouseTransfer(owner,true)
                                        &&!repo.findById(asset.containerId()).hasCargo()&&tank.getFluidAmount()==5300,"Free management unload failed");
                                    helper.succeed();
                                });
                            });
                });
    }
}
