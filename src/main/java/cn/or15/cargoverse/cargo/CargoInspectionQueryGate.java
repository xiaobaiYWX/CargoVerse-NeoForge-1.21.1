package cn.or15.cargoverse.cargo;

/** Rate limits accepted queries, without rejected requests postponing the next available slot. */
final class CargoInspectionQueryGate {
    private long accepted;
    private boolean initialized;

    boolean acquire(long tick) {
        if (initialized && tick >= accepted && tick - accepted < 2) return false;
        accepted = tick;
        initialized = true;
        return true;
    }
}
