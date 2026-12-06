package cn.or15.cargoverse.worldui.slider;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Common-side component metadata for packaged slider rendering and feedback. */
public final class WorldUiSliderRegistry {
    public static final WorldUiSliderRegistry GLOBAL =
        new WorldUiSliderRegistry();

    private final Map<Key, WorldUiSliderSpec> sliders = new LinkedHashMap<>();

    public synchronized void register(WorldUiSliderSpec spec) {
        Objects.requireNonNull(spec, "spec");
        WorldUiSliderSpec previous = this.sliders.putIfAbsent(
            spec.registryKey(), spec);
        if (previous != null) {
            throw new IllegalStateException("Duplicate World UI slider: "
                + spec.registryKey());
        }
    }

    public synchronized Optional<WorldUiSliderSpec> get(Key key) {
        return Optional.ofNullable(this.sliders.get(
            Objects.requireNonNull(key, "key")));
    }

    public record Key(ResourceLocation definitionId, String sliderId) {
        public Key {
            Objects.requireNonNull(definitionId, "definitionId");
            Objects.requireNonNull(sliderId, "sliderId");
        }
    }
}
