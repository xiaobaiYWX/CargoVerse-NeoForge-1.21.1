package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

public record CargoUnloaderViewState(long revision, boolean bound,
    CargoUnloaderDisplaySnapshot snapshot, long animationKey, boolean areaReady)
    implements WorldUiViewState {
    public CargoUnloaderViewState(long revision, boolean bound, CargoUnloaderDisplaySnapshot snapshot, long animationKey) {
        this(revision, bound, snapshot, animationKey, true);
    }
    public CargoUnloaderViewState {
        snapshot = snapshot == null ? CargoUnloaderDisplaySnapshot.EMPTY : snapshot;
    }
}
