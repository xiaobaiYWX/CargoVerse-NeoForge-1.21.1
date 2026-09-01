package cn.or15.cargoverse.worldui;

/** Implemented by a controller block entity; no Menu or Screen is involved. */
public interface WorldUiController {
    boolean isWorldUiStructureValid();

    WorldUiTargetSnapshot worldUiTargetSnapshot();
}
