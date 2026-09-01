package cn.or15.cargoverse.client.worldui;

/** Shared outward offsets that keep every World UI render pass in a stable order. */
public final class WorldUiRenderLayers {
    public static final double BACKGROUND = 0.0005D;
    public static final double CONTENT_BACKDROP = 0.0015D;
    public static final double CONTENT = 0.0020D;
    public static final double FOREGROUND = 0.0025D;
    public static final double FRAME = 0.0060D;
    public static final double INTERACTION = 0.0080D;

    private WorldUiRenderLayers() {
    }
}
