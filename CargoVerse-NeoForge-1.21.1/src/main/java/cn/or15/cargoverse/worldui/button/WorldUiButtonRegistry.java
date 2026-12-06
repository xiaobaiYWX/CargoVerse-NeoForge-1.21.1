package cn.or15.cargoverse.worldui.button;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Common-side metadata registry used by server dispatch and client animation. */
public final class WorldUiButtonRegistry {
    public static final WorldUiButtonRegistry GLOBAL = new WorldUiButtonRegistry();

    private final Map<Key, WorldUiButtonSpec> buttons = new LinkedHashMap<>();

    public synchronized void register(WorldUiButtonSpec spec) {
        Objects.requireNonNull(spec, "spec");
        WorldUiButtonSpec previous = this.buttons.putIfAbsent(
            spec.registryKey(), spec);
        if (previous != null) {
            throw new IllegalStateException("Duplicate World UI button: "
                + spec.registryKey());
        }
    }

    public synchronized Optional<WorldUiButtonSpec> get(Key key) {
        return Optional.ofNullable(this.buttons.get(Objects.requireNonNull(key, "key")));
    }

    public Optional<WorldUiButtonSpec> get(WorldUiButtonKey key) {
        return get(Objects.requireNonNull(key, "key").registryKey());
    }

    public record Key(ResourceLocation definitionId, String surfaceId,
                      String elementId) {
        public Key {
            Objects.requireNonNull(definitionId, "definitionId");
            Objects.requireNonNull(surfaceId, "surfaceId");
            Objects.requireNonNull(elementId, "elementId");
        }
    }
}
