package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.production.*;
import net.minecraft.util.RandomSource;
import java.util.*;

public record TradePointState(String tradePointId, int prosperityLevel, double prosperityExperience, double activity,
    long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime, int inactiveDays,
    double currentDayTradeValue, long lastActivityDay, TradePointProductionLayout productionLayout,
    Map<String, Double> inputsCargoUnits, Map<String, Double> outputCargoUnits,
    Map<String, CargoGoodEconomyState> cargoGoodEconomy) {
    public TradePointState {
        tradePointId = TradePointStateSupport.safe(tradePointId);
        prosperityLevel = Math.max(0, Math.min(100, prosperityLevel));
        prosperityExperience = finite(prosperityExperience);
        activity = Math.min(1, finite(activity));
        totalTradeValue = Math.max(0,totalTradeValue);
        totalCargoBought = Math.max(0,totalCargoBought); totalCargoSold = Math.max(0,totalCargoSold);
        inactiveDays = Math.max(0,inactiveDays);
        currentDayTradeValue = finite(currentDayTradeValue); lastActivityDay = Math.max(0,lastActivityDay);
        Objects.requireNonNull(productionLayout);
        inputsCargoUnits = TradePointStateSupport.immutableCargoUnits(inputsCargoUnits);
        outputCargoUnits = TradePointStateSupport.immutableCargoUnits(outputCargoUnits);
        if (!productionLayout.inputGoods().equals(inputsCargoUnits.keySet()) || !productionLayout.outputGoods().equals(outputCargoUnits.keySet()))
            throw new IllegalArgumentException("Stock keys must exactly match persisted production layout");
        cargoGoodEconomy = Map.copyOf(cargoGoodEconomy);
    }
    static TradePointState initial(String id, long time, TradePointDefinition definition) {
        var snapshot = CargoDataReloadListener.INSTANCE.snapshot();
        var config = Objects.requireNonNull(definition, "definition");
        var layout = TradePointProductionResolver.resolve(config,snapshot.cargo(),snapshot.productionLinePools(),RandomSource.create(id.hashCode()));
        return initial(id,time,config,layout);
    }
    static TradePointState empty(String id, long time) {
        return new TradePointState(id, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            TradePointStateSupport.dayIndex(time,
                TradePointDefinition.DEFAULT_TICKS_PER_DAY),
            TradePointProductionLayout.EMPTY, Map.of(), Map.of(), Map.of());
    }
    static TradePointState initial(String id,long time,TradePointDefinition config,TradePointProductionLayout layout) {
        return new TradePointState(id,config.initialProsperityLevel(),0,config.initialActivity(),0,0,0,0,0,0,
            TradePointStateSupport.dayIndex(time,config.ticksPerDay()),layout,zeros(layout.inputGoods()),zeros(layout.outputGoods()),Map.of());
    }
    private static Map<String,Double> zeros(Set<String> goods) { Map<String,Double> values = new LinkedHashMap<>(); goods.forEach(good -> values.put(good,0D)); return values; }
    private static double finite(double value) { return !Double.isFinite(value) || value < 0 ? 0 : value; }
    public double prosperity() { return prosperityLevel; }
    public TradePointState withCargoGoodEconomy(Map<String,CargoGoodEconomyState> economy) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,activity,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,inactiveDays,currentDayTradeValue,lastActivityDay,productionLayout,inputsCargoUnits,outputCargoUnits,economy);
    }
    public TradePointState withInventories(Map<String,Double> inputs,Map<String,Double> outputs) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,activity,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,inactiveDays,currentDayTradeValue,lastActivityDay,productionLayout,inputs,outputs,cargoGoodEconomy);
    }
    public TradePointState withProductionLayout(TradePointProductionLayout layout) {
        if (!productionLayout.inputGoods().equals(layout.inputGoods())
            || !productionLayout.outputGoods().equals(layout.outputGoods())) {
            throw new IllegalArgumentException("Slot updates cannot change production inventory keys");
        }
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,activity,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,inactiveDays,currentDayTradeValue,lastActivityDay,layout,inputsCargoUnits,outputCargoUnits,cargoGoodEconomy);
    }
}
