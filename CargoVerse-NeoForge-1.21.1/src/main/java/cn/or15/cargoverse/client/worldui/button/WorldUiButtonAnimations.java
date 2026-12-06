package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.network.WorldUiButtonPressPacket;
import cn.or15.cargoverse.worldui.button.WorldUiButtonAnimationSpec;
import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import cn.or15.cargoverse.worldui.button.WorldUiButtonPressCurve;
import cn.or15.cargoverse.worldui.button.WorldUiButtonRegistry;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Only live presses are retained; invisible completed presses expire during client maintenance. */
public final class WorldUiButtonAnimations {
    private static final Map<WorldUiButtonKey, Press> PRESSES =
        new LinkedHashMap<>(32, 0.75F, true);

    public static synchronized void receive(WorldUiButtonPressPacket packet) {
        Objects.requireNonNull(packet, "packet");
        var animation = WorldUiButtonRegistry.GLOBAL.get(packet.key()).map(spec -> spec.animation())
            .orElse(WorldUiButtonAnimationSpec.DEFAULT);
        PRESSES.put(packet.key(), new Press(System.nanoTime(), animation));
    }

    public static synchronized float progress(WorldUiButtonKey key) {
        return progressAt(key, System.nanoTime());
    }

    /** Press fill is optional; model movement uses the full animation independently. */
    public static synchronized float fillProgress(WorldUiButtonKey key) {
        Press press = PRESSES.get(Objects.requireNonNull(key, "key"));
        if (press == null || !press.animation().pressFill()) return 0.0F;
        return progressAt(key, System.nanoTime());
    }

    static synchronized float progressAt(WorldUiButtonKey key, long nowNanos) {
        Press press = PRESSES.get(Objects.requireNonNull(key, "key"));
        if (press == null) return 0.0F;
        WorldUiButtonAnimationSpec animation = press.animation();
        double elapsed = Math.max(0L, nowNanos - press.startedNanos()) / 1_000_000_000.0D;
        float progress = (float) WorldUiButtonPressCurve.progress(elapsed, animation);
        if (elapsed >= animation.totalSeconds()) PRESSES.remove(key);
        return progress;
    }

    public static synchronized void clear() {
        PRESSES.clear();
    }

    public static synchronized void prune() {
        long nowNanos = System.nanoTime();
        Iterator<Press> iterator = PRESSES.values().iterator();
        while (iterator.hasNext()) {
            Press press = iterator.next();
            long elapsed = nowNanos - press.startedNanos();
            if (elapsed < 0L || elapsed / 1_000_000_000.0D >= press.animation().totalSeconds()) iterator.remove();
        }
    }

    private record Press(long startedNanos, WorldUiButtonAnimationSpec animation) {}

    private WorldUiButtonAnimations() {
    }
}
