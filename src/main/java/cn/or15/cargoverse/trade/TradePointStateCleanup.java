package cn.or15.cargoverse.trade;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class TradePointStateCleanup {
    private TradePointStateCleanup() {
    }

    static TradePointCleanupResult cleanup(TradePointStateStore states,
                                           TradePointRegistrationStore registrations,
                                           TradePointDynamicStateStore dynamicStates,
                                           long gameTime, long retentionTicks) {
        Set<String> removed = states.removeKeysIf(id -> !registrations.contains(id));
        removed.forEach(dynamicStates::remove);
        int removedCargoStats = 0;
        if (retentionTicks > 0L) {
            for (TradePointState state : states.snapshot().values()) {
                Map<String, CargoTypeEconomyState> retained = new LinkedHashMap<>();
                for (Map.Entry<String, CargoTypeEconomyState> entry : state.cargoTypeEconomy().entrySet()) {
                    CargoTypeEconomyState stats = entry.getValue();
                    boolean pending = stats.pendingBuyTrades() > 0 || stats.pendingSellTrades() > 0;
                    if (!pending && expired(gameTime, stats.lastTradeGameTime(), retentionTicks)) {
                        removedCargoStats++;
                    } else {
                        retained.put(entry.getKey(), stats);
                    }
                }
                if (retained.size() != state.cargoTypeEconomy().size()) {
                    states.put(state.withCargoTypeEconomy(retained));
                }
            }
        }
        return new TradePointCleanupResult(removed.size(), removedCargoStats);
    }

    private static boolean expired(long gameTime, long sinceGameTime, long retentionTicks) {
        return gameTime >= sinceGameTime && gameTime - sinceGameTime >= retentionTicks;
    }
}
