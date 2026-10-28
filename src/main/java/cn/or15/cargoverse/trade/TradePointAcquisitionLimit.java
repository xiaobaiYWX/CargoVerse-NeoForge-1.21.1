package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoNumbers;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pure per-good daily acquisition quota rules; disabled entries stay unlimited. */
public final class TradePointAcquisitionLimit {
    private TradePointAcquisitionLimit() {
    }

    public static int acquiredToday(TradePointState state, String cargoGood) {
        if (state == null) return 0;
        return state.currentDayAcquisitionUnits().getOrDefault(
            ItemCargoKey.normalize(cargoGood), 0);
    }

    public static int remainingNative(TradePointState state,String good,cn.or15.cargoverse.cargo.content.CargoMeasure measure) {
        var entry=state==null?null:state.resourceCatalog().acquisition(good).orElse(null);
        if(entry==null) return 0;
        if(!entry.dailyLimitEnabled()) return Integer.MAX_VALUE;
        return (int)Math.clamp(Math.min(Integer.MAX_VALUE,(long)entry.dailyLimitPerGood()*measure.transferStep())-acquiredToday(state,good),0,Integer.MAX_VALUE);
    }
    public static boolean accepts(TradePointState state,String good,int nativeAmount,cn.or15.cargoverse.cargo.content.CargoMeasure measure) {
        return nativeAmount>0 && nativeAmount<=remainingNative(state,good,measure);
    }
    static Map<String,Integer> record(TradePointState state,String good,int amount,cn.or15.cargoverse.cargo.content.CargoMeasure measure) {
        var entry=state.resourceCatalog().acquisition(good).orElse(null);
        if(entry==null || amount<=0 || !entry.dailyLimitEnabled()) return state.currentDayAcquisitionUnits();
        if(!accepts(state,good,amount,measure)) throw new IllegalStateException("Daily acquisition limit exceeded for "+good);
        var updated=new LinkedHashMap<>(state.currentDayAcquisitionUnits());
        updated.put(good,CargoNumbers.saturatedAdd(acquiredToday(state,good),amount)); return Map.copyOf(updated);
    }
}
