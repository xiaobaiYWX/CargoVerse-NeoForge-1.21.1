package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class TradePointStateStore {
    private final Map<String, TradePointState> states = new LinkedHashMap<>();

    TradePointState getOrCreate(String id, long gameTime, TradePointDefinition definition) {
        String key = TradePointStateSupport.safe(id);
        TradePointState current = this.states.get(key);
        if (current != null) return current;
        TradePointState initial = TradePointState.initial(key, gameTime, definition);
        if (this.states.size() < SavedDataLimits.MAX_ENTRIES) this.states.put(key, initial);
        return initial;
    }

    boolean hasCapacity() { return states.size() < SavedDataLimits.MAX_ENTRIES; }

    boolean contains(String id) {
        return this.states.containsKey(TradePointStateSupport.safe(id));
    }

    TradePointState current(String id) {
        return this.states.get(TradePointStateSupport.safe(id));
    }

    boolean put(TradePointState state) {
        if (state == null) return false;
        String key = TradePointStateSupport.safe(state.tradePointId());
        if (!this.states.containsKey(key) && this.states.size() >= SavedDataLimits.MAX_ENTRIES) return false;
        return !state.equals(this.states.put(key, state));
    }

    boolean remove(String id) {
        return this.states.remove(TradePointStateSupport.safe(id)) != null;
    }

    Set<String> removeKeysIf(Predicate<String> predicate) {
        Set<String> removed = new java.util.HashSet<>();
        this.states.keySet().removeIf(key -> {
            if (!predicate.test(key)) return false;
            removed.add(key);
            return true;
        });
        return Set.copyOf(removed);
    }

    Map<String, TradePointState> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.states));
    }

    void load(Map<String, TradePointState> values) {
        this.states.clear();
        values.entrySet().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .forEach(entry -> this.states.put(TradePointStateSupport.safe(entry.getKey()), entry.getValue()));
    }
}
