package cn.or15.cargoverse.worldui.action;

/** Result returned to a block's direct-interaction bridge. */
public record WorldUiDispatchResult(Kind kind) {
    public enum Kind { PASS, HANDLED, REJECTED }

    public static WorldUiDispatchResult pass() {
        return new WorldUiDispatchResult(Kind.PASS);
    }

    public static WorldUiDispatchResult handled() {
        return new WorldUiDispatchResult(Kind.HANDLED);
    }

    public static WorldUiDispatchResult rejected() {
        return new WorldUiDispatchResult(Kind.REJECTED);
    }
}
