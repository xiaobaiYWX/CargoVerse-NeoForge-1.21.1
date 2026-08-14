package cn.or15.cargoverse.physics;

public final class CargoPhysicsAdapters {
    private static final CargoPhysicsAdapter CURRENT = SableCargoPhysicsAdapter.INSTANCE;

    private CargoPhysicsAdapters() {
    }

    public static CargoPhysicsAdapter current() {
        return CURRENT;
    }
}
