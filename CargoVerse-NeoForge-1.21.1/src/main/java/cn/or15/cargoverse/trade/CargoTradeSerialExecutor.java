package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Serializes cargo trades per logical server and makes stale reads impossible inside a trade. */
final class CargoTradeSerialExecutor {
    private static final Map<Object, Object> LOCKS = new WeakHashMap<>();

    private CargoTradeSerialExecutor() {
    }

    static <T> T execute(ServerLevel level, Supplier<T> operation) {
        return executeFor(level.getServer(), operation);
    }

    static <T> T executeFor(Object serverIdentity, Supplier<T> operation) {
        if (serverIdentity == null || operation == null) {
            throw new IllegalArgumentException("Server identity and operation are required");
        }
        Object lock;
        synchronized (LOCKS) {
            lock = LOCKS.computeIfAbsent(serverIdentity, ignored -> new Object());
        }
        synchronized (lock) {
            return cn.or15.cargoverse.cargo.transport.CargoTransportService.duringTransfer(operation);
        }
    }
}
