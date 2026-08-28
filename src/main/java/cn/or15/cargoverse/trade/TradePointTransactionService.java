package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
/** Activity counts base-value cargo throughput, never payment prices or click counts. */
public final class TradePointTransactionService {
    private TradePointTransactionService() {}
    public static void recordPurchase(ServerLevel level,String id,String good,int value,int units) { recordTrade(level,id,good,value,0,units,false,false); }
    public static void recordSale(ServerLevel level,String id,String good,int value,int experience,int units) { recordTrade(level,id,good,value,experience,units,true,true); }
    public static void recordShopSale(ServerLevel level,String id,String good,int value,int units) { recordTrade(level,id,good,value,0,units,false,false); }
    public static void recordEquipmentPurchase(ServerLevel level,String id,int value) {
        if (!TradePointRegistrationService.isActive(level,id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var s = TradePointDayProcessor.recoveredState(level,id);
        data.put(new TradePointState(s.tradePointId(),s.prosperityLevel(),s.prosperityExperience(),s.activity(),
            add(s.totalTradeValue(),value),s.totalCargoBought(),s.totalCargoSold(),level.getGameTime(),s.inactiveDays(),
            s.currentDayTradeValue(),s.lastActivityDay(),s.productionLayout(),s.inputsCargoUnits(),s.outputCargoUnits(),s.cargoGoodEconomy()));
    }
    private static void recordTrade(ServerLevel level,String id,String good,int value,int experience,int units,boolean input,boolean addStock) {
        if (!TradePointRegistrationService.isActive(level,id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var config = TradePointDefinitionResolver.resolve(level,id);
        var s = TradePointDayProcessor.recoveredState(level,id);
        var definition = CargoDataReloadListener.INSTANCE.get().good(ResourceLocation.tryParse(good)).orElse(null);
        if (definition == null || !(input ? s.inputsCargoUnits() : s.outputCargoUnits()).containsKey(good)) return;
        data.put(applyCargoTrade(s,config,good,definition.baseValue(),value,experience,units,input,addStock,level.getGameTime()));
    }
    static TradePointState applyCargoTrade(TradePointState s,TradePointDefinition config,String good,double baseValue,
        int value,int experience,int units,boolean input,boolean addStock,long time) {
        units = Math.max(0,units); value = Math.max(0,value);
        var progress = TradePointProgressionService.addProsperityExperience(config,s.prosperityLevel(),s.prosperityExperience(),input ? experience : 0);
        Map<String,Double> inputs = new LinkedHashMap<>(s.inputsCargoUnits());
        if (addStock && input) inputs.put(good,Math.min(config.inputCapacity(progress.level()),inputs.getOrDefault(good,0D)+units));
        Map<String,CargoGoodEconomyState> economy = new LinkedHashMap<>(s.cargoGoodEconomy());
        var old = economy.getOrDefault(good,CargoGoodEconomyState.empty(good));
        boolean dynamic = config.pricing().dynamicEnabled();
        economy.put(good,new CargoGoodEconomyState(good,old.buyModifier(),old.sellModifier(),old.previousBuyModifier(),old.previousSellModifier(),
            dynamic && !input ? addInt(old.pendingBuyTrades(),1) : old.pendingBuyTrades(),
            dynamic && input ? addInt(old.pendingSellTrades(),1) : old.pendingSellTrades(),
            addInt(old.boughtCount(),input ? units : 0),addInt(old.soldCount(),input ? 0 : units),add(old.tradeValue(),value),time));
        double daily = s.currentDayTradeValue()+TradePointProgressionService.tradeActivityValue(units,baseValue,input,config);
        return new TradePointState(s.tradePointId(),progress.level(),progress.experience(),s.activity(),add(s.totalTradeValue(),value),
            addInt(s.totalCargoBought(),input ? units : 0),addInt(s.totalCargoSold(),input ? 0 : units),time,s.inactiveDays(),
            Double.isFinite(daily) ? daily : Double.MAX_VALUE,s.lastActivityDay(),s.productionLayout(),inputs,s.outputCargoUnits(),economy);
    }
    private static long add(long a,long b) { return Math.max(0,a) > Long.MAX_VALUE-Math.max(0,b) ? Long.MAX_VALUE : Math.max(0,a)+Math.max(0,b); }
    private static int addInt(int a,int b) { return (int)Math.min(Integer.MAX_VALUE,add(a,b)); }
}
