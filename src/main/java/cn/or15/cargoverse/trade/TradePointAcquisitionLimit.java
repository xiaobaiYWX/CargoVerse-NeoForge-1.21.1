package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoNumbers;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.AcquisitionEntry;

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

    public static int remainingNative(TradePointState state, String good, CargoMeasure measure) {
        var entry = state == null ? null : state.resourceCatalog().acquisition(good).orElse(null);
        return remainingNative(state, entry, measure);
    }

    /** The catalogue viewer already resolved its entry; avoid a second linear lookup per card. */
    public static int remainingNative(TradePointState state, AcquisitionEntry entry, CargoMeasure measure) {
        if (entry == null) return 0;
        if (!entry.dailyLimitEnabled()) return Integer.MAX_VALUE;
        long dailyLimit = Math.min(Integer.MAX_VALUE, (long) entry.dailyLimitPerGood() * measure.transferStep());
        return (int) Math.clamp(dailyLimit - acquiredToday(state, entry.cargoGood().toString()), 0, Integer.MAX_VALUE);
    }

    public static boolean accepts(TradePointState state, String good, int nativeAmount, CargoMeasure measure) {
        return nativeAmount > 0 && nativeAmount <= remainingNative(state, good, measure);
    }

    static Map<String, Integer> record(TradePointState state, String good, int amount, CargoMeasure measure) {
        var entry = state.resourceCatalog().acquisition(good).orElse(null);
        if (entry == null || amount <= 0 || !entry.dailyLimitEnabled()) return state.currentDayAcquisitionUnits();
        if (!accepts(state, good, amount, measure)) {
            throw new IllegalStateException("Daily acquisition limit exceeded for " + good);
        }
        var updated = new LinkedHashMap<>(state.currentDayAcquisitionUnits());
        updated.put(good, CargoNumbers.saturatedAdd(acquiredToday(state, good), amount));
        return Map.copyOf(updated);
    }
}
