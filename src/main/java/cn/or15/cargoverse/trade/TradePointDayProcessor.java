package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import net.minecraft.server.level.ServerLevel;
/** The sole lazy settlement entrypoint; work is bounded by selected recipes, not idle days. */
public final class TradePointDayProcessor {
    private TradePointDayProcessor() {}
    public static TradePointState recoveredState(ServerLevel level,String id) {
        var resolved = TradePointDefinitionResolver.resolveBound(level,id);
        if (resolved.isEmpty()) return TradePointState.empty(
            TradePointIds.normalize(id), level.getGameTime());
        var data = TradePointEconomySavedData.get(level);
        var config = resolved.get();
        String key = TradePointIds.effective(id);
        if (data == null) return TradePointState.initial(key,0,config);
        var current = data.getOrCreate(key,level.getGameTime(),config);
        var recovered = recover(current,level.getGameTime(),config);
        data.put(recovered);
        return recovered;
    }
    public static boolean advanceTradeDays(ServerLevel level,String id,int days) {
        if (!TradePointRegistrationService.isActive(level,id)) return false;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return false;
        var config = TradePointDefinitionResolver.resolve(level,id);
        var state = recoveredState(level,id);
        long extra = Math.max(1,Math.min(10000,days));
        long futureDay = state.lastActivityDay() > Long.MAX_VALUE-extra ? Long.MAX_VALUE : state.lastActivityDay()+extra;
        long time = futureDay > Long.MAX_VALUE/config.ticksPerDay() ? Long.MAX_VALUE : futureDay*config.ticksPerDay();
        var advanced = recover(state,time,config);
        data.put(withDay(advanced,state.lastActivityDay()));
        return true;
    }
    static TradePointState recover(TradePointState state,long time,TradePointDefinition definition) {
        return recover(state,time,definition,CargoDataReloadListener.INSTANCE.get());
    }
    static TradePointState recover(TradePointState state,long time,TradePointDefinition definition,
                                  cn.or15.cargoverse.cargo.data.CargoDataSet goods) {
        long day = TradePointStateSupport.dayIndex(time,definition.ticksPerDay());
        // Clock rollback never settles the same day twice or discards pending value.
        if (day <= state.lastActivityDay()) return state;
        long days = day-state.lastActivityDay();
        var activity = TradePointProgressionService.recoverActivity(state.activity(),days,state.currentDayTradeValue(),definition);
        var stocks = TradePointInventoryService.recover(state,definition,activity.productionScale(),goods);
        long idle = state.currentDayTradeValue() > 0 ? days-1 : Math.min(Integer.MAX_VALUE,(long)state.inactiveDays()+Math.min(days,Integer.MAX_VALUE));
        var prices = TradePointPricingService.recoverPrices(state.cargoGoodEconomy(),definition,days);
        return new TradePointState(state.tradePointId(),state.prosperityLevel(),state.prosperityExperience(),activity.activity(),
            state.totalTradeValue(),state.totalCargoBought(),state.totalCargoSold(),state.lastTradeGameTime(),
            (int)Math.min(Integer.MAX_VALUE,idle),0,day,state.productionLayout(),stocks.inputs(),stocks.outputs(),prices);
    }
    private static TradePointState withDay(TradePointState s,long day) {
        return new TradePointState(s.tradePointId(),s.prosperityLevel(),s.prosperityExperience(),s.activity(),s.totalTradeValue(),
            s.totalCargoBought(),s.totalCargoSold(),s.lastTradeGameTime(),s.inactiveDays(),s.currentDayTradeValue(),day,
            s.productionLayout(),s.inputsCargoUnits(),s.outputCargoUnits(),s.cargoGoodEconomy());
    }
}
