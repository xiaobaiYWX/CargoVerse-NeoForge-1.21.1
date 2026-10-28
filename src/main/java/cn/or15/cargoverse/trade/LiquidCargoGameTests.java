package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.content.*;
import cn.or15.cargoverse.cargo.fluid.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.playertrade.*;
import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.registry.*;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import cn.or15.cargoverse.currency.CurrencyService;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.trade.resource.*;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.server.level.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class LiquidCargoGameTests {
    private static ServerPlayer player(ServerLevel level,UUID id) {
        var player=FakePlayerFactory.get(level,new GameProfile(id,"LiquidCourier"));
        var wallet=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get()); VoidSettlementUnitItem.setBalance(wallet,1000); player.getInventory().setItem(0,wallet);
        PlayerShippingProfileSavedData.get(level).register(id,"LiquidCourier",0,"test",ResourceLocation.parse("cargoverse:skyport"),
            new RegistrationPointDefinition(ResourceLocation.parse("test:liquid_registration"),"Test","cargo","M",List.of(),0));
        return player;
    }
    private static CargoContainerInstance asset(ServerLevel level,UUID owner) {
        var def=CargoDataReloadListener.INSTANCE.get().container(ResourceLocation.parse("cargoverse:spl/cistern_sd_m")).orElseThrow();
        var equipment=new CargoContainerSnapshot(def.displayName(),"",def.template().toString(),def.manufacturer().toString(),"M",2,def.capacity(),def.emptyMass(),List.of("liquid"),List.of(),CurrencyService.DEFAULT_CURRENCY_ID,0);
        var repo=CargoInstanceRepository.get(level);
        var asset=new CargoContainerInstance(repo.allocateId(),owner,"liquid-test",def.id().toString(),equipment,CargoLoad.EMPTY,null,"active","",0,0,BlockPos.ZERO);
        repo.save(asset); return asset;
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="liquid_codec")
    public static void exactComponentsFrozenMassAndRemaindersRoundTrip(GameTestHelper helper) {
        var level=helper.getLevel(); var sample=new FluidStack(Fluids.WATER,1300);
        sample.set(DataComponents.CUSTOM_NAME,Component.literal("Fluid variant"));
        var id=FluidCargoIdentity.capture(sample,level.registryAccess());
        var asset=asset(level,UUID.randomUUID()); var loaded=LiquidCargoService.append(level,asset,id,1300,13);
        var raw=CargoContentCodec.encode(loaded.load().content());
        var decoded=(FluidCargoLoad)CargoContentCodec.decode(raw,level.registryAccess());
        helper.assertTrue(decoded.amount()==1300 && Math.abs(decoded.cargoMass()-1.3)<1e-9
            && FluidStack.isSameFluidSameComponents(decoded.identity().restore(level.registryAccess()),sample),"Fluid variant/mass lost on reload");
        helper.assertTrue(CargoLoadMutation.remove(loaded.load(),1000).units()==300,"Remainder rounded away");
        raw.getCompound("Data").putInt("Amount",0);
        boolean rejected=false; try {CargoContentCodec.decode(raw,level.registryAccess());} catch(RuntimeException expected) {rejected=true;}
        helper.assertTrue(rejected,"Malformed fluid silently became empty cargo"); helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=55,batch="liquid_tank_commit")
    public static void nativeTanksPublicMoneyAndRollbackRemainAtomic(GameTestHelper helper) {
        var setup=PlayerTradeVaultGameTests.setup(helper); var level=helper.getLevel(); var core=setup.core();
        var tankPos=helper.absolutePos(new BlockPos(10,1,10)); level.setBlock(tankPos,AllBlocks.FLUID_TANK.getDefaultState(),Block.UPDATE_ALL);
        var receiverPos=tankPos.north(); level.setBlock(receiverPos,ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState().setValue(PlayerTradeVaultReceiverBlock.FACING,Direction.NORTH),Block.UPDATE_ALL);
        helper.runAfterDelay(5,()-> {
            var receiver=(PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(receiverPos);
            helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(receiver,core),"Tank receiver did not connect");
            var tank=((FluidTankBlockEntity)level.getBlockEntity(tankPos)).getTankInventory(); tank.setFluid(new FluidStack(Fluids.WATER,2300));
            var owner=player(level,core.ownerId()); var bank=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(bank,1000);core.installSettlementUnit(bank);
            var id=FluidCargoIdentity.capture(new FluidStack(Fluids.WATER,1),level.registryAccess()); var key=id.key().toString();
            core.configureListingOffer(key,true,7,true); core.configureListingOffer(key,false,3,true);
            var asset=asset(level,owner.getUUID());
            var p=LiquidCargoService.preview(level,owner,core,"",asset,id,false,3,false);
            helper.assertTrue(p.allowed() && p.amount()==2300 && p.price()==17,"Fractional warehouse stock rounded up or priced per mB: " + p);
            helper.assertTrue(LiquidCargoService.commit(level,owner,core,"",p,false,false),"Public liquid load failed");
            var loaded=CargoInstanceRepository.get(level).findById(asset.containerId());
            helper.assertTrue(tank.getFluidAmount()==0 && loaded.load().units()==2300 && core.walletBalance()==1017
                && CurrencyService.availableValue(owner,CurrencyService.DEFAULT_CURRENCY_ID)==983,"Native stock/cargo/money diverged");
            var zero=LiquidCargoService.preview(level,owner,core,"",loaded,id,false,1,false);
            helper.assertTrue(!zero.allowed() && !LiquidCargoService.commit(level,owner,core,"",zero,false,false) && tank.getFluidAmount()==0,"Empty tank was sold");
            var unload=LiquidCargoService.preview(level,owner,core,"",loaded,id,true,1,false);
            for(String checkpoint:List.of("liquid.asset","liquid.point_statistics")) {
            try(var failure=CargoTradeTransaction.failAtForTesting(checkpoint)) {
                helper.assertTrue(!LiquidCargoService.commit(level,owner,core,"",unload,true,false),"Injected failure succeeded");
            } catch(Exception error) {throw new RuntimeException(error);}
            helper.assertTrue(tank.getFluidAmount()==0 && CargoInstanceRepository.get(level).findById(asset.containerId()).load().units()==2300
                && core.walletBalance()==1017 && CurrencyService.availableValue(owner,CurrencyService.DEFAULT_CURRENCY_ID)==983,"Rollback lost fluid or money");
            }
            helper.assertTrue(LiquidCargoService.commit(level,owner,core,"",unload,true,false) && tank.getFluidAmount()==1000,"Unload did not return exact fluid");
            var saved=core.saveWithoutMetadata(level.registryAccess()); core.loadWithComponents(saved,level.registryAccess());
            helper.assertTrue(core.listing(key).salePrice()==7 && core.listing(key).purchasePrice()==3,"Fluid quotations were not persisted");
            tank.setFluid(new FluidStack(Fluids.LAVA,tank.getCapacity()));core.refreshVaultStock();
            var current=CargoInstanceRepository.get(level).findById(asset.containerId());
            helper.assertTrue(!LiquidCargoService.preview(level,owner,core,"",current,id,true,1,false).allowed(),"Wrong/full tank accepted water");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=30,batch="liquid_natural")
    public static void naturalQuotesLoadAndAwardExperiencePerBucketNotPerMb(GameTestHelper helper) {
        var level=helper.getLevel(); var data=CargoDataReloadListener.INSTANCE.get();
        var pos=helper.absolutePos(new BlockPos(1,1,1)); helper.setBlock(new BlockPos(1,1,1),ModBlocks.TRADE_POINT_INFORMATION_CABINET.get());
        var def=CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().iterator().next(); String point="fluid-"+UUID.randomUUID();
        TradePointStructureInstanceSavedData.get(level).register(point,def.id().toString(),"test:natural_liquid",level.dimension().location().toString(),pos);
        ((TradePointInformationCabinetBlockEntity)level.getBlockEntity(pos)).bindTradePointRegistration(point,def.id().toString());
        var owner=player(level,UUID.randomUUID());var asset=asset(level,owner.getUUID());
        var id=FluidCargoIdentity.capture(new FluidStack(Fluids.WATER,1),level.registryAccess()); data.registerFluid(id);
        var saleTable=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:water_sale"),com.google.gson.JsonParser.parseString("""
            {"schema_version":3,"sales":[{"rule_id":"water","type":"liquid","fluid":"minecraft:water","unit_price":5,"stock":{"initial":3,"capacity":10,"daily_restock":0}}],"acquisitions":[]}
            """).getAsJsonObject());
        var economy=TradePointEconomySavedData.get(level); economy.put(TradePointState.initial(point,level.getGameTime(),def,saleTable.catalog()));
        helper.assertTrue(CargoLoadingService.tryLoadAtTradePoint(owner,point,asset.containerId(),id.key().toString(),2).success(),"Natural liquid loading failed");
        helper.assertTrue(TradePointInventoryService.outputUnits(level,point,id.key().toString())==1
            && CurrencyService.availableValue(owner,CurrencyService.DEFAULT_CURRENCY_ID)==990,"Station stock or price not bucket-based");
        var buy=new TradePointResourceCatalog.AcquisitionEntry("water",id.key(),false,0,1,3,2,3);
        economy.put(TradePointState.initial(point,level.getGameTime(),def,new TradePointResourceCatalog(List.of(),List.of(buy))));
        helper.assertTrue(CargoUnloaderTransactionService.tryUnload(owner,point,asset.containerId(),1).success(),"Natural liquid unloading failed");
        helper.assertTrue(CargoShippingLicenseSavedData.get(level).getExperience(owner.getUUID())==2
            && CurrencyService.availableValue(owner,CurrencyService.DEFAULT_CURRENCY_ID)==993
            && CargoInstanceRepository.get(level).findById(asset.containerId()).load().units()==1000,"Experience/price multiplied by native mB instead of buckets");
        var loaded=CargoInstanceRepository.get(level).findById(asset.containerId());
        CargoInstanceRepository.get(level).save(loaded.withLoad(CargoLoadMutation.remove(loaded.load(),700)));
        helper.assertTrue(CargoUnloaderTransactionService.tryUnload(owner,point,asset.containerId(),1).success(),"Public sub-bucket tail sale failed");
        helper.assertTrue(CurrencyService.availableValue(owner,CurrencyService.DEFAULT_CURRENCY_ID)==994
            && CargoShippingLicenseSavedData.get(level).getExperience(owner.getUUID())==2
            && !CargoInstanceRepository.get(level).findById(asset.containerId()).hasCargo(),"Tail money was not rounded up, experience not rounded down, or native tail remained");
        helper.succeed();
    }
    private LiquidCargoGameTests() {}
    @GameTest(template="rail_empty",timeoutTicks=70,batch="liquid_terminal_confirmation")
    public static void publicTerminalConfirmationAndManagementUseLiquidRouting(GameTestHelper helper) {
        var setup=PlayerTradeVaultGameTests.setup(helper);var level=helper.getLevel();var core=setup.core();
        CargoTransferConfirmationGameTests.bindArea(helper,core,false,new BlockPos(8,1,1));
        CargoTransferConfirmationGameTests.bindArea(helper,core,true,new BlockPos(8,1,9));
        var tankPos=helper.absolutePos(new BlockPos(16,1,16));level.setBlock(tankPos,AllBlocks.FLUID_TANK.getDefaultState(),Block.UPDATE_ALL);
        var receiverPos=tankPos.north();level.setBlock(receiverPos,ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState().setValue(PlayerTradeVaultReceiverBlock.FACING,Direction.NORTH),Block.UPDATE_ALL);
        var managerPos=helper.absolutePos(new BlockPos(1,1,18));var block=ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(managerPos,block.defaultBlockState(),Block.UPDATE_ALL);block.setPlacedBy(level,managerPos,block.defaultBlockState(),null,ItemStack.EMPTY);
        var manager=(PlayerTradePointAuxiliaryBlockEntity)level.getBlockEntity(managerPos);
        var managementCorner=manager.markerGroundPosition();
        for(var pos:List.of(managementCorner.west(4),managementCorner.north(4),managementCorner.west(4).north(4)))
            level.setBlock(pos,ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get().defaultBlockState(),Block.UPDATE_ALL);
        helper.assertTrue(PlayerTradeAreaFormationService.form(level,managerPos)==PlayerTradeAreaFormationService.Result.SUCCESS,"Management area did not form");
        helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(manager,core),"Warehouse terminal did not connect");
        helper.runAfterDelay(5,()-> {
            helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(level.getBlockEntity(receiverPos),core),"Tank did not connect");
            var tank=((FluidTankBlockEntity)level.getBlockEntity(tankPos)).getTankInventory();tank.setFluid(new FluidStack(Fluids.WATER,5300));
            var owner=player(level,core.ownerId());var bank=new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());VoidSettlementUnitItem.setBalance(bank,1000);core.installSettlementUnit(bank);core.enableTrading();
            String key="cargoverse:liquid/minecraft/water";core.configureListingOffer(key,true,7,true);core.configureListingOffer(key,false,3,true);
            var loader=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(core.componentPosition(PlayerTradePointComponentType.LOADER));
            var unloader=(PlayerCargoTerminalBlockEntity)level.getBlockEntity(core.componentPosition(PlayerTradePointComponentType.UNLOADER));
            var asset=asset(level,owner.getUUID());var repo=CargoInstanceRepository.get(level);
            var physical=new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",helper.absolutePos(new BlockPos(10,1,3)),1,1,1,1);
            repo.save(asset.withPhysical(physical));owner.setPos(loader.getBlockPos().getCenter());loader.setRequestedUnits(2);
            helper.assertTrue(loader.executeTransaction(owner),"Liquid loader did not open confirmation");
            var token=CargoTransferOrderService.pendingToken(owner);
            helper.assertTrue(token!=null && !repo.findById(asset.containerId()).hasCargo() && tank.getFluidAmount()==5300,"Preview moved fluid");
            CargoTransferOrderService.confirm(owner,loader.getBlockPos(),token);
            var loaded=repo.findById(asset.containerId());
            helper.assertTrue(loaded.load().units()==2000 && tank.getFluidAmount()==3300,"Confirmed load did not use native mB");
            CargoTransferOrderService.confirm(owner,loader.getBlockPos(),token);
            helper.assertTrue(tank.getFluidAmount()==3300,"Replayed confirmation extracted twice");
            repo.save(loaded.withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",helper.absolutePos(new BlockPos(10,1,11)),1,1,1,1)));
            owner.setPos(unloader.getBlockPos().getCenter());unloader.setRequestedUnits(1);
            helper.assertTrue(unloader.executeTransaction(owner),"Liquid unloader did not open confirmation");
            token=CargoTransferOrderService.pendingToken(owner);helper.assertTrue(token!=null,"Missing unload token");CargoTransferOrderService.confirm(owner,unloader.getBlockPos(),token);
            helper.assertTrue(repo.findById(asset.containerId()).load().units()==1000 && tank.getFluidAmount()==4300,"Unloader still routed fluid through item service");
            repo.save(repo.findById(asset.containerId()).withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",managementCorner.west(2).north(2),1,1,1,1)));
            owner.setPos(managerPos.getCenter());helper.assertTrue(manager.selectWarehouse(owner,PlayerWarehouseType.LIQUID) && manager.toggleWarehouseMode(owner),"Liquid management mode not editable");
            helper.assertTrue(manager.executeWarehouseTransfer(owner,true) && !repo.findById(asset.containerId()).hasCargo() && tank.getFluidAmount()==5300,"Free management unload failed");
            helper.succeed();
        });
    }
}
