package cn.or15.vstrade.physics;

import net.neoforged.fml.ModList;

public final class CargoPhysicsAdapters {
    private CargoPhysicsAdapters() {
    }

    public static CargoPhysicsAdapter current() {
        if (isLoaded("sable") && isClassPresent("dev.ryanhcode.sable.api.SubLevelAssemblyHelper")) {
            return SableCargoPhysicsAdapter.INSTANCE;
        }
        return NoopCargoPhysicsAdapter.INSTANCE;
    }

    private static boolean isLoaded(String modId) {
        try {
            return ModList.get().isLoaded(modId);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean isClassPresent(String className) {
        try {
            Class.forName(className, false, CargoPhysicsAdapters.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }
}
