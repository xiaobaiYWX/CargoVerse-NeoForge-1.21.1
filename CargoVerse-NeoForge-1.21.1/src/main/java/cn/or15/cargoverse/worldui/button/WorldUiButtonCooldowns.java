package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Per-controller cooldown shared by all players, released when that controller unloads. */
public final class WorldUiButtonCooldowns {
    private final Map<WorldUiController, Map<WorldUiButtonRegistry.Key, Press>> presses = new WeakHashMap<>();

    public boolean tryPress(WorldUiController controller, WorldUiButtonSpec spec, long tick) {
        int duration = Math.max(spec.animation().cooldownTicks(), spec.animation().actionDelayTicks());
        if (duration == 0) return true;
        var buttons = presses.computeIfAbsent(controller, ignored -> new HashMap<>());
        var previous = buttons.get(spec.registryKey());
        if (previous != null && tick >= previous.tick() && tick - previous.tick() < previous.duration()) return false;
        buttons.put(spec.registryKey(), new Press(tick, duration));
        return true;
    }

    private record Press(long tick, int duration) {}
}
