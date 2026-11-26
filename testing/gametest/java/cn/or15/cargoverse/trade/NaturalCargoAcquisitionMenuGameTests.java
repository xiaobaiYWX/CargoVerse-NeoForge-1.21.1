package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.blockentity.*;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.menu.*;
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
public class NaturalCargoAcquisitionMenuGameTests {
    @GameTest(template="rail_empty",timeoutTicks=35,batch="natural_acquisition_catalogue")
    public static void quotationBrowsingWorksWithoutCargoAndNeverChangesTheTerminalOrStartsATransfer(GameTestHelper h) {
        var level=h.getLevel();String point="acquisition-menu-"+UUID.randomUUID();
        var corePos=h.absolutePos(new BlockPos(1,1,1));
        level.setBlock(corePos,ModBlocks.TRADE_POINT_INFORMATION_CABINET.get().defaultBlockState(),3);
        var definition=CargoDataReloadListener.INSTANCE.snapshot().tradePoints().values().iterator().next();
        ((TradePointInformationCabinetBlockEntity)level.getBlockEntity(corePos)).bindTradePointRegistration(point,definition.id().toString());
        var table=ResourceTableDefinition.fromJson(ResourceLocation.parse("test:acquisition_menu"),JsonParser.parseString("""
            {"schema_version":3,"sales":[{"rule_id":"stone","item":"minecraft:stone","unit_price":1}],"acquisitions":[
              {"rule_id":"apple","item":"minecraft:apple","unit_price":10,"daily_limit":1},
              {"rule_id":"bread","item":"minecraft:bread","unit_price":20},
              {"rule_id":"carrot","item":"minecraft:carrot","unit_price":15,"min_prosperity_level":1},
              {"rule_id":"beetroot","item":"minecraft:beetroot","unit_price":12,"min_prosperity_level":2},
              {"rule_id":"water","type":"liquid","fluid":"minecraft:water","unit_price":3,"daily_limit":1},
              {"rule_id":"sheep","type":"living","entity":"minecraft:sheep","unit_price":5,"daily_limit":2}
            ]}
            """).getAsJsonObject());
        var economy=TradePointEconomySavedData.get(level);
        var initial=TradePointState.initial(point,level.getGameTime(),definition,table.catalog()).withSupply(0,TradePointSupplyProgress.EMPTY);
        economy.put(initial);
        var pos=h.absolutePos(new BlockPos(10,1,10));
        level.setBlock(pos,ModBlocks.CARGO_UNLOADER.get().defaultBlockState(),3);
        h.assertTrue(CargoUnloaderBlock.placeMissingParts(level,pos,Direction.NORTH),"Acquisition footprint blocked");
        var terminal=(CargoUnloaderBlockEntity)level.getBlockEntity(pos);terminal.bindTradePointInstance(point);
        var viewer=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"QuoteViewer"));viewer.setPos(pos.getCenter());
        var other=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"QuoteViewerTwo"));other.setPos(pos.getCenter());
        var first=new NaturalCargoAcquisitionMenu(81,viewer.getInventory(),terminal);
        var second=new NaturalCargoAcquisitionMenu(82,other.getInventory(),terminal);
        var display=terminal.display();long revision=terminal.uiRevision();double amount=terminal.requestedUnits();
        first.broadcastChanges();second.broadcastChanges();
        h.assertTrue(first.slots.isEmpty() && first.rows().size()==6 && first.rows().equals(second.rows()),"Catalogue needs cargo, contains item slots or exposes sale-only entries");
        h.assertTrue(first.rows().stream().map(NaturalCargoAcquisitionRow::unlockProsperityLevel).toList()
            .equals(List.of(0, 0, 0, 0, 1, 2)), "Available offers must come first, then locked offers in unlock order");
        var locked=first.rows().stream().filter(row->row.key().equals("minecraft:carrot")).findFirst().orElseThrow();
        h.assertTrue(locked.unlockProsperityLevel()==1 && initial.acquisition(locked.key()).isEmpty(),
            "The catalogue omitted the locked acquisition requirement or exposed a live quote");
        for(int button:new int[]{-1,0,1,4,513})h.assertTrue(!first.clickMenuButton(viewer,button),"Read-only menu accepted a surface selection packet");
        first.acceptSnapshot(List.of());h.assertTrue(first.rows().size()==6,"Server accepted a client-style snapshot overwrite");
        h.assertTrue(economy.getOrCreate(point,level.getGameTime(),definition).equals(initial),"Browsing changed stock, quota or trade statistics");
        h.assertTrue(display.equals(terminal.display()) && revision==terminal.uiRevision() && amount==terminal.requestedUnits()
            && CargoTransferTestAccess.pendingToken(viewer)==null && !terminal.transferFlight().playing(level.getGameTime(),1),
            "Catalogue browsing changed the surface, created a confirmation or started a flight");
        var water=first.rows().stream().filter(row->CargoSelectors.kind(row.key()).isFluid()).findFirst().orElseThrow();
        var sheep=first.rows().stream().filter(row->CargoSelectors.kind(row.key())==cn.or15.cargoverse.cargo.content.CargoKind.LIVING).findFirst().orElseThrow();
        var updated=TradePointTransactionService.applyCargoTrade(initial,definition,"minecraft:apple",0,64,true,level.getGameTime(),CargoMeasure.items(64));
        updated=TradePointTransactionService.applyCargoTrade(updated,definition,water.key(),0,500,true,level.getGameTime(),CargoMeasure.LIQUID);
        updated=TradePointTransactionService.applyCargoTrade(updated,definition,sheep.key(),0,1,true,level.getGameTime(),CargoMeasure.ENTITIES);
        economy.put(updated.withSupply(1,TradePointSupplyProgress.EMPTY));
        h.runAfterDelay(11,()->{
            first.broadcastChanges();second.broadcastChanges();
            var apple=first.rows().stream().filter(row->row.key().equals("minecraft:apple")).findFirst().orElseThrow();
            var bread=first.rows().stream().filter(row->row.key().equals("minecraft:bread")).findFirst().orElseThrow();
            h.assertTrue(apple.soldOut() && apple.remaining()==0,"Exhausted acquisition quota was not marked sold out");
            h.assertTrue(bread.unlimited() && !bread.soldOut(),"Unlimited acquisition was marked sold out");
            h.assertTrue(first.rows().getLast().unlockProsperityLevel()==2
                && first.rows().subList(0,5).stream().noneMatch(NaturalCargoAcquisitionRow::locked)
                && first.rows().subList(0,5).stream().anyMatch(row->row.key().equals(locked.key())),
                "The open catalogue did not move the unlocked offer ahead of the locked offer");
            h.assertTrue(first.rows().stream().filter(row->row.key().equals(water.key())).findFirst().orElseThrow().remaining()==500,"Fluid tail quota was rounded to a full bucket");
            h.assertTrue(first.rows().stream().filter(row->row.key().equals(sheep.key())).findFirst().orElseThrow().remaining()==1,"Living acquisition quota did not count individuals");
            h.assertTrue(first.rows().equals(second.rows()) && terminal.display().equals(display) && terminal.uiRevision()==revision,"Open catalogues desynchronised or mutated the terminal");
            viewer.setPos(pos.getCenter().add(100,0,0));h.assertTrue(!first.stillValid(viewer) && second.stillValid(other),"A distant or foreign viewer retained menu access");
            terminal.bindTradePointInstance("");h.assertTrue(!second.stillValid(other),"Unbound terminal kept its catalogue usable");
            h.succeed();
        });
    }
}
