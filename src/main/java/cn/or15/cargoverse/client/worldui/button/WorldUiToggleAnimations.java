package cn.or15.cargoverse.client.worldui.button;

import cn.or15.cargoverse.worldui.button.WorldUiButtonKey;
import cn.or15.cargoverse.worldui.button.WorldUiToggleAnimationSpec;
import cn.or15.cargoverse.client.gui.instrument.InstrumentStateCache;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Recently visible toggle states survive arbitrary active populations, not a fixed LRU quota. */
public final class WorldUiToggleAnimations {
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
        if (state == null || nowNanos - state.lastAccess >= InstrumentStateCache.IDLE_NANOS
            || nowNanos - state.lastAccess < 0L) {
            STATES.put(key, new State(target, target, nowNanos));
            return target;
        }
        state.lastAccess = nowNanos;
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

    public static void prune() { pruneAt(System.nanoTime()); }

    static synchronized void pruneAt(long nowNanos) {
        Iterator<State> iterator = STATES.values().iterator();
        while (iterator.hasNext()) {
            long elapsed = nowNanos - iterator.next().lastAccess;
            if (elapsed >= 0L && elapsed < InstrumentStateCache.IDLE_NANOS) break;
            iterator.remove();
        }
    }

    private static final class State {
        private final double startAngle;
        private final double targetAngle;
        private final long startedNanos;
        private long lastAccess;
        private boolean settled;

        private State(double startAngle, double targetAngle,
                      long startedNanos) {
            this.startAngle = startAngle;
            this.targetAngle = targetAngle;
            this.startedNanos = startedNanos;
            this.lastAccess = startedNanos;
            this.settled = Double.compare(startAngle, targetAngle) == 0;
        }

        private double sample(long nowNanos, double durationSeconds) {
            if (settled) return targetAngle;
            double elapsed = Math.max(0L, nowNanos - this.startedNanos)
                / 1_000_000_000.0D;
            if (elapsed >= durationSeconds) {
                settled = true;
                return targetAngle;
            }
            double linear = Math.min(1.0D, elapsed / durationSeconds);
            double eased = linear * linear * (3.0D - 2.0D * linear);
            return this.startAngle
                + (this.targetAngle - this.startAngle) * eased;
        }

    }

    private WorldUiToggleAnimations() {
    }
}
