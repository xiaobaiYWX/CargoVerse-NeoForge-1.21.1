package cn.or15.cargoverse.physics;

import net.neoforged.fml.ModList;

public final class CargoPhysicsAdapters {
    private static volatile CargoPhysicsAdapter resolved;

    private CargoPhysicsAdapters() {
    }

    public static CargoPhysicsAdapter current() {
        CargoPhysicsAdapter current = resolved;
        if (current != null) {
            return current;
        }
        synchronized (CargoPhysicsAdapters.class) {
            if (resolved == null) {
                resolved = isLoaded("sable") && isClassPresent("dev.ryanhcode.sable.api.SubLevelAssemblyHelper")
                    ? SableCargoPhysicsAdapter.INSTANCE
                    : NoopCargoPhysicsAdapter.INSTANCE;
            }
            return resolved;
        }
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
