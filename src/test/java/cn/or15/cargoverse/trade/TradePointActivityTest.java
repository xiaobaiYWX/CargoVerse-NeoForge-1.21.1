package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.trade.production.TradePointProductionLayout;
import org.junit.jupiter.api.Test;
import java.time.Duration;
import java.util.*;
import static cn.or15.cargoverse.trade.TradePointTestData.*;
import static org.junit.jupiter.api.Assertions.*;

class TradePointActivityTest {
    private TradePointState state(double activity,double daily) {
        return new TradePointState("port",0,0,activity,0,0,0,0,0,daily,0,layout(),Map.of(FOOD,100D),Map.of(ORE,0D),Map.of());
    }
    @Test void sameDayAndRollbackNeverClearPendingValueOrProduce() {
        var state = state(0.4,500);
        assertSame(state,TradePointDayProcessor.recover(state,23999,definition(),goods()));
        assertSame(state,TradePointDayProcessor.recover(state,-24000,definition(),goods()));
    }
    @Test void settlesPendingDayBeforeExponentialIdleDecay() {
        var result = TradePointDayProcessor.recover(state(0.8,500),24000*11L,definition(),goods());
        assertEquals(0.725*Math.pow(0.75,10),result.activity(),1e-12);
        assertEquals(0,result.currentDayTradeValue());
        assertEquals(11,result.lastActivityDay());
        assertEquals(10,result.inactiveDays());
        assertSame(result,TradePointDayProcessor.recover(result,24000*11L,definition(),goods()));
    }
    @Test void productionScaleMatchesDailyAnalyticalSumAndKeepsConversionRatio() {
        var result = TradePointDayProcessor.recover(state(0.4,1000),24000*5L,definition(),goods());
        double first = 0.55, expectedScale = 0;
        for (int day=0;day<5;day++) expectedScale += 0.8+0.7*first*Math.pow(0.75,day);
        assertEquals(expectedScale*4,result.outputCargoUnits().get(ORE),1e-9);
        assertEquals(100-expectedScale*3,result.inputsCargoUnits().get(FOOD),1e-9);
    }
    @Test void activityIsBaseValueTimesQuantityAndSideWeightNotPriceOrClickCount() {
        var json = config();
        json.getAsJsonObject("activity").addProperty("input_trade_weight",0.5);
        json.getAsJsonObject("activity").addProperty("output_trade_weight",2);
        var config = definition(json);
        var initial = state(0.4,0);
        var bulk = TradePointTransactionService.applyCargoTrade(initial,config,FOOD,10,9999,0,10,true,false,1);
        var split = initial;
        for (int i=0;i<10;i++) split = TradePointTransactionService.applyCargoTrade(split,config,FOOD,10,1,0,1,true,false,1);
        assertEquals(50,bulk.currentDayTradeValue());
        assertEquals(bulk.currentDayTradeValue(),split.currentDayTradeValue());
        assertEquals(initial.activity(),bulk.activity());
        var output = TradePointTransactionService.applyCargoTrade(bulk,config,ORE,10,1,0,3,false,false,2);
        assertEquals(110,output.currentDayTradeValue());
        assertEquals(10,output.totalCargoBought());
        assertEquals(3,output.totalCargoSold());
        assertEquals(0,output.cargoGoodEconomy().get(ORE).pendingBuyTrades());
    }
    @Test void boundaryResponseRatesAndDailyLoadClampAreFinite() {
        for (double response : new double[]{0,1}) {
            var json = config(); json.getAsJsonObject("activity").addProperty("response_rate",response);
            var config = definition(json);
            var day = TradePointProgressionService.recoverActivity(0.4,1,Double.MAX_VALUE,config);
            assertEquals(response == 0 ? 0.4 : 1,day.activity(),1e-12);
            var idle = TradePointProgressionService.recoverActivity(0.4,5000,Double.MAX_VALUE,config);
            assertEquals(response == 0 ? 0.4 : 0,idle.activity(),1e-12);
            assertTrue(Double.isFinite(idle.productionScale()));
        }
        var json = config(); json.getAsJsonObject("activity").addProperty("max_daily_load",0.5);
        assertEquals(0.125,TradePointProgressionService.recoverActivity(0,1,1e8,definition(json)).activity(),1e-12);
    }
    @Test void hugeOfflineCatchUpIsBoundedAndNaturalProductionSaturates() {
        var natural = new TradePointProductionLayout(List.of(resolved("natural",ORE,6,null,0)));
        var config = definition();
        var initial = TradePointState.initial("port",0,config,natural);
        assertTimeout(Duration.ofSeconds(2),()->{
            var result = TradePointDayProcessor.recover(initial,24000L*1_000_000_000,config,goods());
            assertEquals(160,result.outputCargoUnits().get(ORE));
            assertEquals(0,result.activity());
            assertEquals(1_000_000_000,result.lastActivityDay());
        });
    }
    @Test void activityNeverChangesDynamicPricesAndDisabledPricesReset() {
        var economy = Map.of(ORE,new CargoGoodEconomyState(ORE,1.2,0.8,1,1,2,1,0,0,0,0));
        var off = TradePointPricingService.recoverPrices(economy,definition(),10).get(ORE);
        assertEquals(1,off.buyModifier()); assertEquals(1,off.sellModifier());
        var json = config(); json.getAsJsonObject("pricing").getAsJsonObject("dynamic_price").addProperty("enabled",true);
        var low = definition(json);
        json.getAsJsonObject("activity").addProperty("initial_activity",1);
        var high = definition(json);
        assertEquals(TradePointPricingService.recoverPrices(economy,low,10),
            TradePointPricingService.recoverPrices(economy,high,10));
    }
}
