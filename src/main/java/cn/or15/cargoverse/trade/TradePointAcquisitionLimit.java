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

    public static int remaining(TradePointState state, String cargoGood) {
        if (state == null) return 0;
        String good = ItemCargoKey.normalize(cargoGood);
        var entry = state.resourceCatalog().acquisition(good).orElse(null);
        if (entry == null) return 0;
        if (!entry.dailyLimitEnabled()) return Integer.MAX_VALUE;
        return Math.max(0, entry.dailyLimitPerGood()
            - acquiredToday(state, good));
    }

    public static boolean accepts(TradePointState state, String cargoGood,
                                  int units) {
        return units > 0 && units <= remaining(state, cargoGood);
    }

    static Map<String, Integer> record(TradePointState state, String cargoGood,
                                       int units) {
        String good = ItemCargoKey.normalize(cargoGood);
        var entry = state.resourceCatalog().acquisition(good).orElse(null);
        if (entry == null || units <= 0 || !entry.dailyLimitEnabled()) {
            return state.currentDayAcquisitionUnits();
        }
        if (!accepts(state, good, units)) {
            throw new IllegalStateException(
                "Daily acquisition limit exceeded for " + good);
        }
        Map<String, Integer> updated = new LinkedHashMap<>(
            state.currentDayAcquisitionUnits());
        updated.put(good, CargoNumbers.saturatedAdd(
            acquiredToday(state, good), units));
        return updated;
    }
}
