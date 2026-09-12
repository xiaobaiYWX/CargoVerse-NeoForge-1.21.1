package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog;
import java.util.*;

public record TradePointState(String tradePointId, int prosperityLevel, double prosperityExperience, double activity,
    long totalTradeValue, int totalCargoBought, int totalCargoSold, long lastTradeGameTime, int inactiveDays,
    double currentDayTradeValue, long lastActivityDay, TradePointResourceCatalog resourceCatalog,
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
        Objects.requireNonNull(resourceCatalog);
        inputsCargoUnits = TradePointStateSupport.immutableCargoUnits(inputsCargoUnits);
        outputCargoUnits = TradePointStateSupport.immutableCargoUnits(outputCargoUnits);
        if (!resourceCatalog.trackedAcquisitionGoods().equals(inputsCargoUnits.keySet())
            || !resourceCatalog.trackedSaleGoods().equals(outputCargoUnits.keySet()))
            throw new IllegalArgumentException("Stock keys must exactly match tracked resource-table entries");
        cargoGoodEconomy = Map.copyOf(cargoGoodEconomy);
    }
    static TradePointState initial(String id, long time, TradePointDefinition definition) {
        var snapshot = CargoDataReloadListener.INSTANCE.snapshot();
        var config = Objects.requireNonNull(definition, "definition");
        var catalog = config.resourceTable() == null ? TradePointResourceCatalog.EMPTY
            : snapshot.resourceTables().resolve(config.resourceTable()).orElseThrow(() ->
                new IllegalStateException("Missing resource table " + config.resourceTable()
                    + " for trade point " + config.id()));
        return initial(id,time,config,catalog);
    }
    static TradePointState empty(String id, long time) {
        return new TradePointState(id, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            TradePointStateSupport.dayIndex(time,
                TradePointDefinition.DEFAULT_TICKS_PER_DAY),
            TradePointResourceCatalog.EMPTY, Map.of(), Map.of(), Map.of());
    }
    static TradePointState initial(String id,long time,TradePointDefinition config,TradePointResourceCatalog catalog) {
        return new TradePointState(id,config.initialProsperityLevel(),0,config.initialActivity(),0,0,0,0,0,0,
            TradePointStateSupport.dayIndex(time,config.ticksPerDay()),catalog,
            catalog.initialAcquisitionInventory(), catalog.initialSaleInventory(), Map.of());
    }
    private static double finite(double value) { return !Double.isFinite(value) || value < 0 ? 0 : value; }
    public double prosperity() { return prosperityLevel; }
    public TradePointState withCargoGoodEconomy(Map<String,CargoGoodEconomyState> economy) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,activity,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,inactiveDays,currentDayTradeValue,lastActivityDay,resourceCatalog,inputsCargoUnits,outputCargoUnits,economy);
    }
    public TradePointState withInventories(Map<String,Double> inputs,Map<String,Double> outputs) {
        return new TradePointState(tradePointId,prosperityLevel,prosperityExperience,activity,totalTradeValue,totalCargoBought,totalCargoSold,
            lastTradeGameTime,inactiveDays,currentDayTradeValue,lastActivityDay,resourceCatalog,inputs,outputs,cargoGoodEconomy);
    }
}
