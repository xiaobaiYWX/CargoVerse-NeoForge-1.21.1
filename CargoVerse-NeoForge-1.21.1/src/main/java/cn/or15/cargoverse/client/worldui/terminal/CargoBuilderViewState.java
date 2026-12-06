package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

public record CargoBuilderViewState(
        long revision,
        String name,
        boolean printing,
        boolean missingMaterials,
        boolean obstructed,
        long animationKey)
        implements WorldUiViewState {}
