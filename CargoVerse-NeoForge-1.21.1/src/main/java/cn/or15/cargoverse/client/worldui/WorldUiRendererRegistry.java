package cn.or15.cargoverse.client.worldui;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Client-only renderer registry keyed by the common World UI definition id. */
public final class WorldUiRendererRegistry {
    public static final WorldUiRendererRegistry GLOBAL = new WorldUiRendererRegistry();

    private final Map<ResourceLocation, Entry<?>> renderers = new LinkedHashMap<>();

    public synchronized <S extends WorldUiViewState> void register(
        ResourceLocation definitionId, Class<S> stateType,
        WorldUiCanvasRenderer<S> renderer) {
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(stateType, "stateType");
        Objects.requireNonNull(renderer, "renderer");
        if (this.renderers.putIfAbsent(definitionId,
            new Entry<>(stateType, renderer)) != null) {
            throw new IllegalArgumentException("Duplicate World UI renderer: " + definitionId);
        }
    }

    public void render(ResourceLocation definitionId, WorldUiRenderContext context,
                       WorldUiViewState state) {
        Objects.requireNonNull(definitionId, "definitionId");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(state, "state");
        Entry<?> entry;
        synchronized (this) {
            entry = this.renderers.get(definitionId);
        }
        if (entry == null) return;
        entry.render(context, state);
    }

    private record Entry<S extends WorldUiViewState>(Class<S> stateType,
                                                      WorldUiCanvasRenderer<S> renderer) {
        private void render(WorldUiRenderContext context, WorldUiViewState state) {
            if (!this.stateType.isInstance(state)) {
                throw new IllegalArgumentException("World UI view-state type mismatch: expected "
                    + this.stateType.getName() + ", got " + state.getClass().getName());
            }
            this.renderer.render(context, this.stateType.cast(state));
        }
    }
}
