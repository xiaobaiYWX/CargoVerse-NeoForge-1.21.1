package cn.or15.cargoverse.cargo;

import java.util.HashMap;
import java.util.Map;

/** Trailing-edge debounce state for physical refresh requests. */
final class CargoPhysicalRefreshSchedule {
    private final Map<Long, Long> notBeforeTicks = new HashMap<>();

    void defer(long containerId, long currentTick, long delayTicks) {
        if (containerId <= 0L) return;
        notBeforeTicks.put(containerId,
            Math.max(0L, currentTick) + Math.max(0L, delayTicks));
    }

    boolean isReady(long containerId, long currentTick) {
        Long notBefore = notBeforeTicks.get(containerId);
        return notBefore == null || currentTick >= notBefore;
    }

    void complete(long containerId) {
        notBeforeTicks.remove(containerId);
    }
}
