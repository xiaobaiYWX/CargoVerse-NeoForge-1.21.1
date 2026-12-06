package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.content.CargoIdentity;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import net.minecraft.server.level.ServerLevel;

/** Server-thread transfer between live endpoints. A preview never reserves stock or space. */
public final class PhysicalTransfer {
    private PhysicalTransfer() {}

    public enum Status {
        READY, MOVED, SOURCE_UNAVAILABLE, DESTINATION_UNAVAILABLE, STOCK_REQUIRED, NO_SPACE, BLOCKED, FAILED
    }

    public record Result(Status status, int units) {
        public boolean ready() { return status == Status.READY; }
        public boolean moved() { return status == Status.MOVED; }
    }

    /** A zero group count takes as much as the destination can accept. */
    public record Request(int groups, boolean existingOnly) {
        public Request {
            if (groups < 0) throw new IllegalArgumentException("Negative transfer quantity");
        }
    }

    /** Native quantity and typed payload, independent of pricing, transport progress and device UI. */
    public record Stock<P>(CargoIdentity identity, CargoMeasure measure, int units, P payload) {}

    public interface Source<P> {
        /** Resolve the current source. Commit reads may settle source-specific state such as transport losses. */
        Stock<P> read(boolean committing);
        void withdraw(Stock<P> stock, int units, Journal journal);
    }

    public interface Destination<P> {
        /** Inspect live storage and return the prefix of the offer it can accept. No world mutation here. */
        Admission plan(Stock<P> stock, int requested, boolean existingOnly);
    }

    public interface Placement {
        /** Durable receivers can record an intent before the source changes. */
        default void stage(Journal journal) {}
        void receive(Journal journal);
    }

    public record Admission(Status status, int units, Placement placement) {
        public static Admission accept(int units, Placement placement) {
            if (units <= 0) throw new IllegalArgumentException("Empty admission");
            return new Admission(Status.READY, units, java.util.Objects.requireNonNull(placement));
        }

        public static Admission reject(Status status) {
            return new Admission(status, 0, null);
        }
    }

    public interface Journal {
        void apply(String checkpoint, Runnable mutation, Runnable rollback);
        void addCompensation(String checkpoint, Runnable rollback);
        void afterCommit(Runnable cleanup);
    }

    public static <P> Result preview(ServerLevel level, Source<P> source, Destination<P> destination, Request request) {
        return run(level, source, destination, request, false);
    }

    /** Always re-plan from live endpoints under the same server lock as cargo trades. */
    public static <P> Result execute(ServerLevel level, Source<P> source, Destination<P> destination, Request request) {
        return run(level, source, destination, request, true);
    }

    private static <P> Result run(ServerLevel level, Source<P> source, Destination<P> destination, Request request, boolean committing) {
        try {
            return committing
                ? CargoTradeSerialExecutor.execute(level, () -> transfer(source, destination, request, true))
                : transfer(source, destination, request, false);
        } catch (RuntimeException failure) {
            CargoVerseMod.LOGGER.error("Physical transfer failed in {}", level.dimension().location(), failure);
            return new Result(Status.FAILED, 0);
        }
    }

    private static <P> Result transfer(Source<P> source, Destination<P> destination, Request request, boolean committing) {
        var stock = source.read(committing);
        if (stock == null || stock.units() <= 0) return new Result(Status.SOURCE_UNAVAILABLE, 0);
        // Bound before multiplying, including when a caller asks for more groups than an int can hold in native units.
        int requested = request.groups() == 0 ? stock.units()
            : (int) Math.min(stock.units(), (long) request.groups() * stock.measure().transferStep());
        var admission = destination.plan(stock, requested, request.existingOnly());
        if (admission.status() != Status.READY) return new Result(admission.status(), 0);
        if (admission.units() < requested && request.groups() != 0) return new Result(Status.NO_SPACE, 0);
        if (admission.units() > requested) throw new IllegalStateException("Destination accepted more than was offered");
        if (!committing) return new Result(Status.READY, admission.units());

        try (var tx = new CargoTradeTransaction()) {
            admission.placement().stage(tx);
            source.withdraw(stock, admission.units(), tx);
            admission.placement().receive(tx);
            tx.commit();
        }
        return new Result(Status.MOVED, admission.units());
    }
}
