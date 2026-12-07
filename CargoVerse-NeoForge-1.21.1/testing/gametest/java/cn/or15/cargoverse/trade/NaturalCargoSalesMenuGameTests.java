package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.worldui.terminal.ContainerLoaderDisplaySnapshot;

import cn.or15.cargoverse.network.CargoTransferOrderPacket;

import net.minecraft.network.chat.Component;

import net.minecraft.network.RegistryFriendlyByteBuf;

import io.netty.buffer.Unpooled;

import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.NaturalCargoSalesMenu;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public class NaturalCargoSalesMenuGameTests {
    @GameTest(template="rail_empty",timeoutTicks=25,batch="natural_sales_selector")
    public static void soldOutProductsRemainSelectableWithoutPurchasingAndRemoteClicksAreRejected(GameTestHelper h) {
        var level=h.getLevel();
        var corePos=h.absolutePos(new BlockPos(1,1,1));
        level.setBlock(corePos,ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState(),3);
        String point="sales-menu-"+UUID.randomUUID();
        var definition=CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().iterator().next();
        ((TradePointInformationCabinetBlockEntity)level.getBlockEntity(corePos))
            .bindTradePointRegistration(point,definition.id().toString());
        var table=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:sales_menu"),JsonParser.parseString("""
            {"schema_version":3,"sales":[
              {"rule_id":"apple","item":"minecraft:apple","unit_price":10,"stock":{"initial":0,"capacity":10}},
              {"rule_id":"bread","item":"minecraft:bread","unit_price":20,"stock":{"initial":2,"capacity":10}},
              {"rule_id":"carrot","item":"minecraft:carrot","unit_price":15,"stock":{"initial":0,"capacity":10},"min_prosperity_level":1},
              {"rule_id":"water","type":"liquid","fluid":"minecraft:water","unit_price":3,"stock":{"initial":0,"capacity":10}},
              {"rule_id":"sheep","type":"living","entity":"minecraft:sheep","unit_price":5,"stock":{"initial":0,"capacity":10}}
            ],"acquisitions":[]}
            """).getAsJsonObject());
        var economy=TradePointEconomySavedData.get(level);
        var initial=TradePointState.initial(point,level.getGameTime(),definition,table.catalog()).withSupply(0,TradePointSupplyProgress.EMPTY);
        economy.put(initial);
        var pos=h.absolutePos(new BlockPos(10,1,10));
        level.setBlock(pos,ModBlocks.CONTAINER_LOADER.get().defaultBlockState(),3);
        h.assertTrue(ContainerLoaderBlock.placeMissingParts(level,pos,Direction.NORTH),"Loader footprint blocked");
        var terminal=(ContainerLoaderBlockEntity)level.getBlockEntity(pos);
        h.assertTrue(terminal.boxManufacturer().isEmpty(),"Unbound terminal did not use the default carton");
        terminal.bindTradePointInstance(point);
        String manufacturer=definition.manufacturer()==null?"":definition.manufacturer().toString();
        h.assertTrue(terminal.boxManufacturer().equals(manufacturer)
            && terminal.getUpdateTag(level.registryAccess()).getString("BoxManufacturer").equals(manufacturer),
            "Terminal carton did not synchronize the station manufacturer");
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SalesViewer"));
        player.setPos(pos.getCenter());
        var menu=new NaturalCargoSalesMenu(71,player.getInventory(),terminal);
        menu.broadcastChanges();
        h.assertTrue(menu.rows().size()==5 && menu.slots.isEmpty(),"Missing locked or sold-out card or unexpected item slots");
        int lockedButton=0;
        for(int i=0;i<menu.rows().size();i++) {
            var offer=menu.rows().get(i);
            String key=offer.key();
            if(key.equals("minecraft:carrot")) {
                lockedButton=i+1;
                h.assertTrue(offer.unlockProsperityLevel()==1 && !offer.soldOut(),"Locked card lost its requirement or showed sold out");
                h.assertTrue(!menu.clickMenuButton(player,lockedButton) && !terminal.display().cargoGood().equals(key),
                    "The server allowed selecting a locked sale");
                continue;
            }
            h.assertTrue(menu.clickMenuButton(player,i+1),"A transport medium was hidden without a container: "+key);
            h.assertTrue(terminal.display().cargoGood().equals(key),"Surface selected a different product");
        }
        int soldOut=java.util.stream.IntStream.range(0,menu.rows().size())
            .filter(i->menu.rows().get(i).soldOut()).findFirst().orElseThrow();
        var row=menu.rows().get(soldOut);
        h.assertTrue(menu.clickMenuButton(player,soldOut+1),"Could not select sold-out product");
        h.assertTrue(terminal.display().cargoGood().equals(row.key()),"GUI did not update surface selection");
        h.assertTrue(TradePointInventoryService.outputUnits(level,point,row.key())==0,"Selection changed stock");
        h.assertTrue(!menu.clickMenuButton(player,0)&&!menu.clickMenuButton(player,513),"Invalid index accepted");
        player.setPos(pos.getCenter().add(100,0,0));
        h.assertTrue(!menu.stillValid(player)&&!menu.clickMenuButton(player,1),"Remote selector action accepted");
        int carrotButton=lockedButton;
        economy.put(initial.withSupply(1,TradePointSupplyProgress.EMPTY));
        player.setPos(pos.getCenter());
        h.runAfterDelay(11,()->{
            menu.broadcastChanges();
            var carrot=menu.rows().get(carrotButton-1);
            h.assertTrue(carrot.key().equals("minecraft:carrot") && !carrot.locked() && carrot.soldOut(),
                "Unlock did not refresh the open catalogue at the same position");
            h.assertTrue(menu.clickMenuButton(player,carrotButton) && terminal.display().cargoGood().equals(carrot.key()),
                "An unlocked sale could not be selected");
            var display = ContainerLoaderDisplaySnapshot.read(terminal.display().write());
            h.assertTrue(display.cargoName().equals(Component.translatable("item.minecraft.carrot")),
                "A terminal update flattened the item translation key");
            h.succeed();
        });
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="natural_sales_capacity_status")
    public static void fullContainerAndEmptyStationHaveDistinctConfirmationMessages(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        level.setBlock(pos,ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState(),3);
        String point="sales-capacity-"+UUID.randomUUID();
        var data=CargoDataReloadListener.INSTANCE.get();
        var definition=CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().iterator().next();
        ((TradePointInformationCabinetBlockEntity)level.getBlockEntity(pos))
            .bindTradePointRegistration(point,definition.id().toString());
        var table=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:capacity_status"),JsonParser.parseString("""
            {"schema_version":3,"sales":[
              {"rule_id":"iron","item":"minecraft:iron_ingot","unit_price":0,"stock":{"initial":10,"capacity":10}}
            ],"acquisitions":[]}
            """).getAsJsonObject());
        var state=TradePointState.initial(point,level.getGameTime(),definition,table.catalog());
        var economy=TradePointEconomySavedData.get(level);
        economy.put(state);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"CapacityViewer"));
        cn.or15.cargoverse.player.PlayerShippingProfileSavedData.get(level).register(player.getUUID(),"CapacityViewer",0,point,
            ResourceLocation.parse("cargoverse:skyport"),new cn.or15.cargoverse.registration.RegistrationPointDefinition(
                ResourceLocation.parse("test:capacity_registration"),"Test","cargo","S"));
        var good=data.good(ResourceLocation.parse("minecraft:iron_ingot")).orElseThrow();
        var box=data.container(ResourceLocation.parse("cargoverse:aui/atlas_sd_s")).orElseThrow();
        var equipment=new cn.or15.cargoverse.cargo.CargoContainerSnapshot(box.displayName(),"",box.template().toString(),
            box.manufacturer().toString(),"S",1,box.capacity(),box.emptyMass(),
            box.allowedCargoClasses().stream().map(CargoClass::id).toList(),List.of(),"",0);
        var repository=cn.or15.cargoverse.cargo.CargoInstanceRepository.get(level);
        long id=repository.allocateId();
        var empty=new cn.or15.cargoverse.cargo.CargoContainerInstance(id,player.getUUID(),"capacity-status",box.id().toString(),
            equipment,cn.or15.cargoverse.cargo.CargoLoad.EMPTY,null,"active","",0,0,pos);
        var full=CargoLoadAssembler.append(level,empty,box,good,equipment.capacityFor(good.transport()),"cargoverse:void_byte",0,0);
        repository.save(full);
        var draft=CargoTransferOrderDraft.forSelection(cn.or15.cargoverse.network.CargoTransferOrderPacket.Operation.LOAD,
            pos,point,id,good.id().toString(),1);
        var backend=new ItemCargoTransferBackend();
        var preview=backend.preview(player,level,draft);
        h.assertTrue(preview!=null && !preview.confirmable() && preview.transferredUnits()==0
            && preview.status().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents message
            && message.getKey().equals("message.cargoverse.container_loader.reason.container_full"),
            "A full container was reported as an empty station");
        var order = preview.packet(pos, UUID.randomUUID(), CargoTransferOrderPacket.Phase.PREVIEW);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            CargoTransferOrderPacket.STREAM_CODEC.encode(buffer, order);
            var restored = CargoTransferOrderPacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(restored.cargoName().equals(Component.translatable("item.minecraft.iron_ingot")),
                "A confirmation preview flattened the item translation key");
        } finally {
            buffer.release();
        }
        h.assertTrue(TradePointInventoryService.consumeOutputAmount(level,point,good.id().toString(),
            good.measure().nativeAmount(10),good.measure()),"Could not empty station stock");
        preview=backend.preview(player,level,draft);
        h.assertTrue(preview.status().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents message
            && message.getKey().endsWith(".container_full"),"Full capacity must take precedence when stock is also empty");
        repository.save(empty);
        preview=backend.preview(player,level,draft);
        h.assertTrue(!preview.confirmable() && preview.status().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents message
            && message.getKey().equals("message.cargoverse.container_loader.reason.stock_empty"),
            "An empty station with available container space must still report insufficient stock");
        h.succeed();
    }

}
