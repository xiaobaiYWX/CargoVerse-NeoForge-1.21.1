package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

public record NaturalCargoAcquisitionViewState(long revision, boolean bound,
    CargoUnloaderDisplaySnapshot snapshot, double requestedMass, long animationKey)
    implements WorldUiViewState {}
