package cn.or15.cargoverse.worldui.action;

/** Result returned by a server-only World UI action. */
public record WorldUiActionResult(boolean accepted) {
    public static WorldUiActionResult success() {
        return new WorldUiActionResult(true);
    }

    public static WorldUiActionResult rejected() {
        return new WorldUiActionResult(false);
    }
}
