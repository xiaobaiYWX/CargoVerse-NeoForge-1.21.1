package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Small synchronous compensation scope for cargo trades. Every persistent
 * mutation registers its inverse before the next mutation is allowed to run.
 */
final class CargoTradeTransaction implements AutoCloseable {
    private static final ThreadLocal<String> TEST_FAILURE_POINT = new ThreadLocal<>();

    private final Deque<Compensation> compensations = new ArrayDeque<>();
    private boolean committed;

    void apply(String checkpoint, Runnable mutation, Runnable compensation) {
        if (this.committed) throw new IllegalStateException("Transaction already committed");
        Compensation undo = new Compensation(checkpoint, compensation);
        this.compensations.addFirst(undo);
        mutation.run();
        checkpoint(checkpoint);
    }

    void addCompensation(String checkpoint, Runnable compensation) {
        if (this.committed) throw new IllegalStateException("Transaction already committed");
        this.compensations.addFirst(new Compensation(checkpoint, compensation));
        checkpoint(checkpoint);
    }

    void commit() {
        this.committed = true;
        this.compensations.clear();
    }

    @Override
    public void close() {
        if (this.committed) return;
        RuntimeException failure = null;
        while (!this.compensations.isEmpty()) {
            Compensation compensation = this.compensations.removeFirst();
            try {
                compensation.action().run();
            } catch (RuntimeException exception) {
                if (failure == null) failure = exception;
                else failure.addSuppressed(exception);
                CargoVerseMod.LOGGER.error("Cargo trade rollback failed at {}",
                    compensation.checkpoint(), exception);
            }
        }
        if (failure != null) {
            CargoVerseMod.LOGGER.error("Cargo trade rollback completed with failures", failure);
        }
    }

    static AutoCloseable failAtForTesting(String checkpoint) {
        String previous = TEST_FAILURE_POINT.get();
        TEST_FAILURE_POINT.set(checkpoint);
        return () -> {
            if (previous == null) TEST_FAILURE_POINT.remove();
            else TEST_FAILURE_POINT.set(previous);
        };
    }

    private static void checkpoint(String checkpoint) {
        if (checkpoint != null && checkpoint.equals(TEST_FAILURE_POINT.get())) {
            throw new InjectedFailure(checkpoint);
        }
    }

    private record Compensation(String checkpoint, Runnable action) {
        private Compensation {
            checkpoint = checkpoint == null ? "unknown" : checkpoint;
            if (action == null) action = () -> {};
        }
    }

    static final class InjectedFailure extends RuntimeException {
        private InjectedFailure(String checkpoint) {
            super("Injected cargo trade failure at " + checkpoint);
        }
    }
}
