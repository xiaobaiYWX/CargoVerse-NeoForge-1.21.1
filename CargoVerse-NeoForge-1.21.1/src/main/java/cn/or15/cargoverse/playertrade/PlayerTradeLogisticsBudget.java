package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.config.CargoVerseConfig;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;

/** Server-wide tokens: queries, activation and repeated manual ticks cannot reset the allowance. */
final class PlayerTradeLogisticsBudget {
    private static final Map<MinecraftServer, PlayerTradeLogisticsBudget> SERVERS = new WeakHashMap<>();
    private int tick = Integer.MIN_VALUE, used, limit, peakUsed, lastUsed;
    private long tickNanos, peakNanos, lastNanos;

    static PlayerTradeLogisticsBudget get(MinecraftServer server) {
        var budget = SERVERS.computeIfAbsent(server, ignored -> new PlayerTradeLogisticsBudget());
        budget.beginTick(server.getTickCount(), CargoVerseConfig.playerTradeLogisticsWorkPerTick.get());
        return budget;
    }

    void beginTick(int currentTick, int configuredLimit) {
        if (tick == currentTick) return;
        lastUsed = used;
        lastNanos = tickNanos;
        tick = currentTick;
        used = 0;
        tickNanos = 0;
        limit = configuredLimit;
    }

    boolean take() {
        if (used >= limit) return false;
        used++;
        peakUsed = Math.max(peakUsed, used);
        return true;
    }
    int remaining() { return limit - used; }
    int used() { return used; }
    int limit() { return limit; }
    int peakUsed() { return peakUsed; }
    void recordTime(long nanos) {
        tickNanos += nanos;
        peakNanos = Math.max(peakNanos, tickNanos);
    }
    long tickNanos() { return tickNanos; }
    long peakNanos() { return peakNanos; }
    int lastUsed() { return lastUsed; }
    long lastNanos() { return lastNanos; }
}
