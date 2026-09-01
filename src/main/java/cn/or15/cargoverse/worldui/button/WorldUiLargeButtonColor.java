package cn.or15.cargoverse.worldui.button;

/** Available authored color variants of the large labeled button. */
public enum WorldUiLargeButtonColor {
    GREY("grey"),
    GREEN("green"),
    YELLOW("yellow"),
    RED("red");

    private final String serializedName;

    WorldUiLargeButtonColor(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return this.serializedName;
    }
}
