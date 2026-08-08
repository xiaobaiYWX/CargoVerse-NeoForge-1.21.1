package cn.or15.vstrade.blockentity;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;

/** Public entry point kept separate from the package-private rail manager. */
public final class CargoRailSableLifecycleBridge {
    private CargoRailSableLifecycleBridge() {
    }

    public static void beforeSubLevelRemoved(ServerSubLevel subLevel) {
        CargoRailManager.beforeSubLevelRemoved(subLevel);
    }
}
