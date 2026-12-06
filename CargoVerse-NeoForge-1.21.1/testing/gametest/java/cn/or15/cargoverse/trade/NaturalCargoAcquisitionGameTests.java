package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import java.util.List;
import java.util.UUID;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public class NaturalCargoAcquisitionGameTests {
    @GameTest(template="rail_empty",timeoutTicks=35,batch="natural_acquisition_receipt")
    public static void unquotedCargoStaysVisibleAndOnlyCommittedTransfersLaunchTheDrone(GameTestHelper h) {
        var level=h.getLevel();var data=CargoDataReloadListener.INSTANCE.get();
        String point="acquisition-"+UUID.randomUUID();
        var anchorPos=h.absolutePos(new BlockPos(1,1,1));
        level.setBlock(anchorPos,ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState(),3);
        var definition=CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().iterator().next();
        ((TradePointInformationCabinetBlockEntity)level.getBlockEntity(anchorPos)).bindTradePointRegistration(point,definition.id().toString());
        var noQuote=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:no_acquisition"),
            JsonParser.parseString("{\"schema_version\":3,\"sales\":[],\"acquisitions\":[]}").getAsJsonObject());
        var economy=TradePointEconomySavedData.get(level);
        economy.put(TradePointState.initial(point,level.getGameTime(),definition,noQuote.catalog()));

        var pos=h.absolutePos(new BlockPos(10,1,10));
        level.setBlock(pos,ModBlocks.CARGO_UNLOADER.get().defaultBlockState(),3);
        h.assertTrue(CargoUnloaderBlock.placeMissingParts(level,pos,Direction.NORTH),"Acquisition footprint blocked");
        var terminal=(CargoUnloaderBlockEntity)level.getBlockEntity(pos);
        var locatorPos=h.absolutePos(new BlockPos(14,1,14));
        level.setBlock(locatorPos,ModBlocks.CONTAINER_UNLOADING_POINT.get().defaultBlockState(),3);
        var locator=(CargoLocatorBlockEntity)level.getBlockEntity(locatorPos);
        locator.bindTradePointInstance(point);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"AcquisitionTest"));
        player.setPos(pos.getCenter());
        PlayerShippingProfileSavedData.get(level).register(player.getUUID(),"AcquisitionTest",0,point,
            ResourceLocation.parse("cargoverse:skyport"),new RegistrationPointDefinition(
                ResourceLocation.parse("test:acquisition_license"),"Test","cargo","S"));
        var box=data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
        var good=data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
        var equipment=new CargoContainerSnapshot(box.displayName(),"",box.template().toString(),box.manufacturer().toString(),"S",1,
            70,box.emptyMass(),box.allowedCargoClasses().stream().map(CargoClass::id).toList(),List.of(),"",0);
        var repository=CargoInstanceRepository.get(level);long id=repository.allocateId();
        var asset=new CargoContainerInstance(id,player.getUUID(),"acquisition",box.id().toString(),equipment,CargoLoad.EMPTY,
            new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",locatorPos.above(),1,1,1,1),"active","",0,0,pos);
        asset=CargoLoadAssembler.append(level,asset,box,good,65,"cargoverse:void_byte",0,0);
        repository.save(asset);
        terminal.bindTradePointInstance(point);terminal.setRequestedUnits(256);
        h.assertTrue(!terminal.display().hasContainer(), "Binding scanned the acquisition area");
        long foreignId = repository.allocateId();
        var foreign = new CargoContainerInstance(foreignId, UUID.randomUUID(), "foreign", box.id().toString(),
            equipment, CargoLoad.EMPTY, asset.physical(), "active", "", 0, 0, pos);
        repository.save(asset.withPhysical(null));
        repository.save(foreign);
        h.assertTrue(terminal.scanContainer() && terminal.display().containerId() == foreignId,
            "Manual scan filtered out another player's cargo");
        repository.save(foreign.withPhysical(null));
        repository.save(asset);
        h.assertTrue(terminal.scanContainer(), "Acquisition scan was rejected");
        h.assertTrue(terminal.display().hasCargo() && terminal.display().cargoGood().equals(good.id().toString())
            && terminal.display().currentUnits()==65 && !terminal.display().sellable(),"Unquoted actual cargo was hidden");
        h.assertTrue(terminal.requestedMass()==0.7,"Acquisition instruments did not use rounded per-item mass");
        h.assertTrue(!terminal.unloadSelectedCargo(player) && CargoTransferTestAccess.pendingToken(player)==null,
            "Unquoted cargo passed the acquisition lever");
        h.assertTrue(!terminal.transferFlight().active(level.getGameTime()),"Rejected transfer launched a drone");

        var quote=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:iron_acquisition"),JsonParser.parseString("""
            {"schema_version":3,"sales":[],"acquisitions":[{"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":0}]}
            """).getAsJsonObject());
        economy.put(TradePointState.initial(point,level.getGameTime(),definition,quote.catalog()));
        h.assertTrue(terminal.unloadSelectedCargo(player),"Accepted cargo did not open confirmation");
        var cancelled=CargoTransferTestAccess.pendingToken(player);CargoTransferOrderService.cancel(player,cancelled);
        h.assertTrue(!terminal.transferFlight().active(level.getGameTime()) && repository.peekById(id).load().units()==65,
            "Opening or cancelling confirmation moved cargo or started the drone");
        h.assertTrue(terminal.unloadSelectedCargo(player),"Fresh confirmation failed");
        var token=CargoTransferTestAccess.pendingToken(player);CargoTransferOrderService.confirm(player,pos,token);
        h.assertTrue(!repository.peekById(id).hasCargo(),"Confirmed acquisition did not unload the tail amount");
        var flight=terminal.transferFlight();
        h.assertTrue(flight.active(level.getGameTime()) && flight.collecting(),"Committed acquisition did not publish collection flight");
        h.assertTrue(Math.abs(flight.target().x-locatorPos.getX()-.5)<1e-6,"Drone target did not use the committed cargo position");
        // Another real transaction must succeed without replacing the active visual receipt.
        repository.save(asset.withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",
            locatorPos.above().east(),1,1,1,1)));
        h.assertTrue(terminal.unloadSelectedCargo(player),"Active collection animation blocked another confirmation");
        token=CargoTransferTestAccess.pendingToken(player);CargoTransferOrderService.confirm(player,pos,token);
        h.assertTrue(!repository.peekById(id).hasCargo() && terminal.transferFlight()==flight,
            "Another acquisition either failed or restarted the active animation");
        repository.save(repository.peekById(id).withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",
            locatorPos.offset(30,1,30),1,1,1,1)));
        h.assertTrue(terminal.transferFlight().equals(flight),"A later cargo movement changed the frozen animation endpoint");
        CargoTransferOrderService.confirm(player,pos,token);
        h.assertTrue(terminal.transferFlight().equals(flight),"Replayed confirmation restarted the drone");
        var saved=terminal.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(!saved.contains("TransferFlight"),"Cosmetic animation leaked into saved transaction state");
        h.assertTrue(terminal.getUpdateTag(level.registryAccess()).contains("TransferFlight"),"Nearby clients cannot see the flight");
        // The same committed receipt also drives the opposite direction at a sales terminal.
        repository.save(repository.peekById(id).withPhysical(asset.physical()));
        var sale=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:drone_sale"),JsonParser.parseString("""
            {"schema_version":3,"sales":[{"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":0,
            "stock":{"initial":10,"capacity":10}}],"acquisitions":[]}
            """).getAsJsonObject());
        economy.put(TradePointState.initial(point,level.getGameTime(),definition,sale.catalog()));
        var salesPos=h.absolutePos(new BlockPos(10,1,20));
        level.setBlock(salesPos,ModBlocks.CONTAINER_LOADER.get().defaultBlockState(),3);
        h.assertTrue(cn.or15.cargoverse.block.ContainerLoaderBlock.placeMissingParts(level,salesPos,Direction.NORTH),"Sales footprint blocked");
        var loadingPos=h.absolutePos(new BlockPos(14,1,20));
        level.setBlock(loadingPos,ModBlocks.CONTAINER_LOADING_POINT.get().defaultBlockState(),3);
        ((CargoLocatorBlockEntity)level.getBlockEntity(loadingPos)).bindTradePointInstance(point);
        var sales=(ContainerLoaderBlockEntity)level.getBlockEntity(salesPos);
        sales.bindTradePointInstance(point);player.setPos(salesPos.getCenter());
        h.assertTrue(!sales.display().hasContainer(), "Binding scanned the sales area");
        h.assertTrue(sales.scanContainer(), "Sales scan was rejected");
        h.assertTrue(sales.loadSelectedCargo(player),"Sales terminal did not open confirmation");
        token=CargoTransferTestAccess.pendingToken(player);CargoTransferOrderService.confirm(player,salesPos,token);
        h.assertTrue(repository.peekById(id).load().units()==64,"Sales confirmation did not load one operation unit");
        h.assertTrue(sales.transferFlight().active(level.getGameTime()) && !sales.transferFlight().collecting(),
            "Sales terminal did not publish an outbound delivery flight");
        var delivery=sales.transferFlight();
        var loaded=repository.peekById(id);
        repository.save(loaded.withPhysical(new CargoPhysicalState(level.dimension().location().toString(),"","",-1,"",
            asset.physical().origin().east(),1,1,1,1)));
        h.assertTrue(sales.loadSelectedCargo(player),"Active delivery animation blocked another confirmation");
        token=CargoTransferTestAccess.pendingToken(player);CargoTransferOrderService.confirm(player,salesPos,token);
        h.assertTrue(repository.peekById(id).load().units()==70 && repository.peekById(id).load().cargoMass()==0.7
                && sales.transferFlight()==delivery,
            "Loading the final six items did not fill the container or preserve the active animation");
        h.assertTrue(!sales.saveWithoutMetadata(level.registryAccess()).contains("TransferFlight"),"Sales flight became persistent cargo data");
        h.succeed();
    }
}
