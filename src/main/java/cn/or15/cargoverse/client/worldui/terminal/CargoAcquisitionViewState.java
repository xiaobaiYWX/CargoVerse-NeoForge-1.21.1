package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

public record CargoAcquisitionViewState(long revision, boolean bound,
    CargoUnloaderDisplaySnapshot snapshot, double requestedMass, long animationKey, int supplyRemaining)
    implements WorldUiViewState {
    public CargoAcquisitionViewState(long revision, boolean bound,
        CargoUnloaderDisplaySnapshot snapshot, double requestedMass, long animationKey) {
        this(revision, bound, snapshot, requestedMass, animationKey, -1);
    }
}
