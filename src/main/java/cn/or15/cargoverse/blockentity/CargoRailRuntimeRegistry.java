package cn.or15.cargoverse.blockentity;

import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.WeakHashMap;

/** Encapsulates level-scoped runtimes so modules never share the backing map. */
final class CargoRailRuntimeRegistry {
    private final Map<ServerLevel, CargoRailLevelRuntime> byLevel = new WeakHashMap<>();

    CargoRailLevelRuntime get(ServerLevel level) {
        return this.byLevel.get(level);
    }

    CargoRailLevelRuntime getOrCreate(ServerLevel level) {
        return this.byLevel.computeIfAbsent(level, ignored -> new CargoRailLevelRuntime());
    }

    void remove(ServerLevel level) {
        this.byLevel.remove(level);
    }
}
