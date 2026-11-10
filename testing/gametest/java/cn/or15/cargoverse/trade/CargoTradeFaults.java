package cn.or15.cargoverse.trade;

/** Scoped fault injection exists only in the GameTest source set. */
public final class CargoTradeFaults {
    private static final ThreadLocal<String> FAILURE_POINT = new ThreadLocal<>();

    public static AutoCloseable failAt(String checkpoint) {
        String previous = FAILURE_POINT.get();
        FAILURE_POINT.set(checkpoint);
        return () -> {
            if (previous == null) FAILURE_POINT.remove();
            else FAILURE_POINT.set(previous);
        };
    }

    public static void checkpoint(String checkpoint) {
        if (checkpoint != null && checkpoint.equals(FAILURE_POINT.get()))
            throw new InjectedFailure(checkpoint);
    }

    public static final class InjectedFailure extends RuntimeException {
        private InjectedFailure(String checkpoint) { super("Injected cargo trade failure at " + checkpoint); }
    }
    private CargoTradeFaults() {}
}
