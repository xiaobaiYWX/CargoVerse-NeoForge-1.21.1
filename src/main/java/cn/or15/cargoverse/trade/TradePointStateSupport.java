package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import java.util.*;
final class TradePointStateSupport {
    private TradePointStateSupport() {}
    static String safe(String value) {
        String result = value == null ? "" : value.trim();
        return result.length() <= SavedDataLimits.MAX_STRING_LENGTH ? result : result.substring(0,SavedDataLimits.MAX_STRING_LENGTH);
    }
    static long dayIndex(long time,long period) { return Math.max(0,time / Math.max(1,period)); }
    static Map<String,Double> immutableCargoUnits(Map<String,Double> source) {
        Map<String,Double> values = new LinkedHashMap<>();
        source.forEach((id,amount) -> {
            if (ItemCargoKey.NONE.id().equals(ItemCargoKey.normalize(id)) || amount == null || !Double.isFinite(amount) || amount < 0)
                throw new IllegalArgumentException("Invalid stock " + id);
            values.put(id,amount);
        });
        return Collections.unmodifiableMap(values);
    }
}
