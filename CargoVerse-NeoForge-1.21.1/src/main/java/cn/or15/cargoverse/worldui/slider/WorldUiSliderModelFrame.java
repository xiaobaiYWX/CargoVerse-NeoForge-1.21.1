package cn.or15.cargoverse.worldui.slider;

/** Component-owned geometry relating the authored slider models to interaction. */
public record WorldUiSliderModelFrame(double thumbDownOffsetMcpx,
                                      double thumbFaceHeightMcpx,
                                      double outlineWidthMcpx,
                                      double highlightClearanceMcpx) {
    public static final WorldUiSliderModelFrame HORIZONTAL =
        new WorldUiSliderModelFrame(0.5D, 1.0D, 0.125D, 0.125D);

    public WorldUiSliderModelFrame {
        nonNegative(thumbDownOffsetMcpx, "thumbDownOffsetMcpx");
        positive(thumbFaceHeightMcpx, "thumbFaceHeightMcpx");
        positive(outlineWidthMcpx, "outlineWidthMcpx");
        nonNegative(highlightClearanceMcpx, "highlightClearanceMcpx");
    }

    private static void positive(double value, String name) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static void nonNegative(double value, String name) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(name + " must be non-negative");
        }
    }
}
