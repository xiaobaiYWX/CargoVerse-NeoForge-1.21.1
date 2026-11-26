package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;

final class TradePointRegistrationStore {
    private final Map<String, TradePointRegistration> registrations = new LinkedHashMap<>();

    TradePointRegistration get(String id) {
        return this.registrations.get(TradePointStateSupport.safe(id));
    }

    boolean contains(String id) {
        return this.registrations.containsKey(TradePointStateSupport.safe(id));
    }

    Change register(String id, TradePointRegistration candidate) {
        return register(id, candidate, true);
    }

    Change register(String id, TradePointRegistration candidate, boolean keepModules) {
        String key = TradePointStateSupport.safe(id);
        if (candidate == null) return Change.NONE;
        String definition = TradePointStateSupport.safe(candidate.definitionId());
        String dimension = TradePointStateSupport.safe(candidate.dimensionId());
        BlockPos pos = candidate.pos();
        if (key.isBlank() || definition.isBlank() || dimension.isBlank() || pos == null) return Change.NONE;
        if (!this.registrations.containsKey(key)
            && this.registrations.size() >= SavedDataLimits.MAX_ENTRIES) return Change.NONE;
        TradePointRegistration previous = this.registrations.get(key);
        Map<String, TradePointModuleBinding> modules = candidate.modules();
        if (keepModules && previous != null && previous.definitionId().equals(definition)) {
            Map<String, TradePointModuleBinding> merged = new LinkedHashMap<>();
            modules.forEach((moduleId, selected) -> {
                TradePointModuleBinding existing = previous.modules().get(moduleId);
                merged.put(moduleId, existing == null ? selected
                    : new TradePointModuleBinding(selected.minProsperityLevel(),
                        existing.definition(), existing.selectedOffers()));
            });
            modules = merged;
        }
        TradePointRegistration next = new TradePointRegistration(definition, dimension, pos.immutable(), modules);
        this.registrations.put(key, next);
        return new Change(!next.equals(previous), previous != null && !previous.definitionId().equals(definition));
    }

    boolean unregister(String id, String dimensionId, BlockPos pos) {
        String key = TradePointStateSupport.safe(id);
        TradePointRegistration current = this.registrations.get(key);
        if (current == null || !TradePointStateSupport.safe(dimensionId).equals(current.dimensionId())
            || pos == null || !pos.equals(current.pos())) return false;
        this.registrations.remove(key);
        return true;
    }

    Map<String, TradePointRegistration> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.registrations));
    }

    void load(Map<String, TradePointRegistration> values) {
        this.registrations.clear();
        values.entrySet().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .forEach(entry -> this.registrations.put(TradePointStateSupport.safe(entry.getKey()), entry.getValue()));
    }

    record Change(boolean changed, boolean definitionChanged) {
        private static final Change NONE = new Change(false, false);
    }
}
