package cn.or15.cargoverse.worldui;

/** Implemented by a controller block entity; no Menu or Screen is involved. */
public interface WorldUiController {
    boolean isWorldUiStructureValid();

    /** Domain policy is checked before resolving surface coordinates or opening a slider session. */
    default boolean isWorldUiInteractionAllowed(net.minecraft.server.level.ServerPlayer player) {
        return true;
    }

    WorldUiTargetSnapshot worldUiTargetSnapshot();
}
