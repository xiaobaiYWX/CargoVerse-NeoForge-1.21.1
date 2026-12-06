package cn.or15.cargoverse.client.worldui;

/** Draws terminal-specific content for one surface; shared chrome is automatic. */
@FunctionalInterface
public interface WorldUiCanvasRenderer<S extends WorldUiViewState> {
    void render(WorldUiRenderContext context, S state);
}
