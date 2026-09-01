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

/** Bounded client-only cache of transient press timestamps. */
public final class WorldUiButtonAnimations {
    private static final int MAX_ENTRIES = 2048;
    private static final Map<WorldUiButtonKey, Long> PRESSES =
        new LinkedHashMap<>(32, 0.75F, true);

    public static synchronized void receive(WorldUiButtonPressPacket packet) {
        Objects.requireNonNull(packet, "packet");
        PRESSES.put(packet.key(), System.nanoTime());
        trimToSize();
    }

    public static synchronized float progress(WorldUiButtonKey key) {
        return progressAt(key, System.nanoTime());
    }

    static synchronized float progressAt(WorldUiButtonKey key, long nowNanos) {
        Long started = PRESSES.get(Objects.requireNonNull(key, "key"));
        if (started == null) return 0.0F;
        WorldUiButtonAnimationSpec animation = WorldUiButtonRegistry.GLOBAL
            .get(key).map(spec -> spec.animation())
            .orElse(WorldUiButtonAnimationSpec.DEFAULT);
        double elapsed = Math.max(0L, nowNanos - started) / 1_000_000_000.0D;
        float progress = (float) WorldUiButtonPressCurve.progress(elapsed, animation);
        if (elapsed >= animation.totalSeconds()) PRESSES.remove(key);
        return progress;
    }

    public static synchronized void clear() {
        PRESSES.clear();
    }

    private static void trimToSize() {
        Iterator<WorldUiButtonKey> iterator = PRESSES.keySet().iterator();
        while (PRESSES.size() > MAX_ENTRIES && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private WorldUiButtonAnimations() {
    }
}
