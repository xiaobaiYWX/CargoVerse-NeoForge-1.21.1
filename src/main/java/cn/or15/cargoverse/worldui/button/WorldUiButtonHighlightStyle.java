package cn.or15.cargoverse.worldui.button;

/** Visual targeting feedback shared by every packaged interaction button. */
public record WorldUiButtonHighlightStyle(double outlineWidthMcpx) {
    /** One eighth of an MC pixel keeps the outline visible without masking the button. */
    public static final WorldUiButtonHighlightStyle THIN =
        new WorldUiButtonHighlightStyle(0.125D);

    public WorldUiButtonHighlightStyle {
        if (!Double.isFinite(outlineWidthMcpx) || outlineWidthMcpx <= 0.0D) {
            throw new IllegalArgumentException("outline width must be positive");
        }
    }

    public double canvasThickness(int canvasWidth, int canvasHeight,
                                  double worldWidthMcpx,
                                  double worldHeightMcpx) {
        double pixelsPerMcpx = Math.min(canvasWidth / worldWidthMcpx,
            canvasHeight / worldHeightMcpx);
        return this.outlineWidthMcpx * pixelsPerMcpx;
    }
}
