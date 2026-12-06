package cn.or15.cargoverse.worldui.button;

/** Arrow direction in the button's local top-down layout. */
public enum WorldUiButtonDirection {
    UP(0.0F, false),
    RIGHT(-90.0F, true),
    DOWN(180.0F, false),
    LEFT(90.0F, true);

    private final float rotationDegrees;
    private final boolean swapsAxes;

    WorldUiButtonDirection(float rotationDegrees, boolean swapsAxes) {
        this.rotationDegrees = rotationDegrees;
        this.swapsAxes = swapsAxes;
    }

    public float rotationDegrees() {
        return this.rotationDegrees;
    }

    public boolean swapsAxes() {
        return this.swapsAxes;
    }
}
