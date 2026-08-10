package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;

/** Public entry point kept separate from the package-private rail manager. */
public final class CargoRailSableLifecycleBridge {
    private CargoRailSableLifecycleBridge() {
    }

    public static void beforeSubLevelRemoved(ServerSubLevel subLevel) {
        CargoRailManager.beforeSubLevelRemoved(subLevel);
    }
}
