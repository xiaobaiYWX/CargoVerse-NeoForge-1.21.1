package cn.or15.cargoverse.trade;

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
              {"rule_id":"water","type":"liquid","fluid":"minecraft:water","unit_price":3,"stock":{"initial":0,"capacity":10}},
              {"rule_id":"sheep","type":"living","entity":"minecraft:sheep","unit_price":5,"stock":{"initial":0,"capacity":10}}
            ],"acquisitions":[]}
            """).getAsJsonObject());
        TradePointEconomySavedData.get(level).put(TradePointState.initial(point,level.getGameTime(),definition,table.catalog()));
        var pos=h.absolutePos(new BlockPos(10,1,10));
        level.setBlock(pos,ModBlocks.CONTAINER_LOADER.get().defaultBlockState(),3);
        h.assertTrue(ContainerLoaderBlock.placeMissingParts(level,pos,Direction.NORTH),"Loader footprint blocked");
        var terminal=(ContainerLoaderBlockEntity)level.getBlockEntity(pos);
        terminal.bindTradePointInstance(point);
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"SalesViewer"));
        player.setPos(pos.getCenter());
        var menu=new NaturalCargoSalesMenu(71,player.getInventory(),terminal);
        menu.broadcastChanges();
        h.assertTrue(menu.rows().size()==4 && menu.slots.isEmpty(),"Missing sold-out card or unexpected item slots");
        for(int i=0;i<menu.rows().size();i++) {
            String key=menu.rows().get(i).key();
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
        h.succeed();
    }
}
