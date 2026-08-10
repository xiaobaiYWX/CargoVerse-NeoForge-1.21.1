package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;

final class TradePointDynamicStateStore {
    private final Map<String, TradePointDynamicState> states = new LinkedHashMap<>();

    TradePointDynamicState get(String id) {
        return this.states.get(TradePointStateSupport.safe(id));
    }

    boolean put(TradePointDynamicState state) {
        if (state == null || state.tradePointId().isBlank()) return false;
        if (!this.states.containsKey(state.tradePointId())
            && this.states.size() >= SavedDataLimits.MAX_ENTRIES) return false;
        return !state.equals(this.states.put(state.tradePointId(), state));
    }

    boolean remove(String id) {
        return this.states.remove(TradePointStateSupport.safe(id)) != null;
    }

    Map<String, TradePointDynamicState> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.states));
    }

    void load(Map<String, TradePointDynamicState> values) {
        this.states.clear();
        values.entrySet().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .forEach(entry -> this.states.put(TradePointStateSupport.safe(entry.getKey()), entry.getValue()));
    }
}
