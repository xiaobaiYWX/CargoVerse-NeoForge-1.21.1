package cn.or15.cargoverse.worldui;

/** Semantic role used by framework-level surface decoration and interaction. */
public enum WorldUiSurfaceKind {
    /** A screen-like surface that receives the shared inset frame. */
    DISPLAY,
    /** Display-only content drawn directly over an authored model surface. */
    OVERLAY,
    /** A physical control face, such as a modelled button, with no screen frame. */
    CONTROL
}
