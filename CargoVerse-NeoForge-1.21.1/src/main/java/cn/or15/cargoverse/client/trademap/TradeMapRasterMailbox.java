package cn.or15.cargoverse.client.trademap;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.function.Consumer;

/** Transfers ownership from the raster worker to the client, or disposes obsolete results immediately. */
final class TradeMapRasterMailbox<T> {
    private final ArrayDeque<T> ready = new ArrayDeque<>();
    private final Consumer<T> dispose;
    private volatile long generation;

    TradeMapRasterMailbox(Consumer<T> dispose) {
        this.dispose = Objects.requireNonNull(dispose);
    }

    long generation() { return generation; }
    boolean isCurrent(long candidate) { return candidate == generation; }

    synchronized void offer(long candidate, T result) {
        if (candidate == generation) ready.addLast(result);
        else dispose.accept(result);
    }

    /** Ownership leaves the mailbox; only the client may poll and upload results. */
    synchronized T poll() { return ready.pollFirst(); }

    synchronized void reset() {
        generation++;
        T result;
        while ((result = ready.pollFirst()) != null) dispose.accept(result);
    }
}
