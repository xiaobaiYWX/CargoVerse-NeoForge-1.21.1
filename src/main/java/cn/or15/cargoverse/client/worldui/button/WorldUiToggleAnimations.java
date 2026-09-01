package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import cn.or15.cargoverse.worldui.button.WorldUiToggleAnimationSpec;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Bounded client cache interpolating persistent toggle state changes. */
public final class WorldUiToggleAnimations {
    private static final int MAX_ENTRIES = 2048;
    private static final Map<WorldUiButtonKey, State> STATES =
        new LinkedHashMap<>(32, 0.75F, true);

    public static synchronized double angle(WorldUiButtonKey key, boolean on,
                                            WorldUiToggleAnimationSpec spec) {
        return angleAt(key, on, spec, System.nanoTime());
    }

    static synchronized double angleAt(WorldUiButtonKey key, boolean on,
                                       WorldUiToggleAnimationSpec spec,
                                       long nowNanos) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(spec, "spec");
        double target = spec.targetAngle(on);
        State state = STATES.get(key);
        if (state == null) {
            STATES.put(key, new State(target, target, nowNanos));
            trimToSize();
            return target;
        }
        double current = state.sample(nowNanos, spec.transitionSeconds());
        if (Double.compare(state.targetAngle, target) != 0) {
            state = new State(current, target, nowNanos);
            STATES.put(key, state);
        }
        return state.sample(nowNanos, spec.transitionSeconds());
    }

    public static synchronized void clear() {
        STATES.clear();
    }

    private static void trimToSize() {
        Iterator<WorldUiButtonKey> iterator = STATES.keySet().iterator();
        while (STATES.size() > MAX_ENTRIES && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private static final class State {
        private final double startAngle;
        private final double targetAngle;
        private final long startedNanos;

        private State(double startAngle, double targetAngle,
                      long startedNanos) {
            this.startAngle = startAngle;
            this.targetAngle = targetAngle;
            this.startedNanos = startedNanos;
        }

        private double sample(long nowNanos, double durationSeconds) {
            double elapsed = Math.max(0L, nowNanos - this.startedNanos)
                / 1_000_000_000.0D;
            double linear = Math.min(1.0D, elapsed / durationSeconds);
            double eased = linear * linear * (3.0D - 2.0D * linear);
            return this.startAngle
                + (this.targetAngle - this.startAngle) * eased;
        }

    }

    private WorldUiToggleAnimations() {
    }
}
