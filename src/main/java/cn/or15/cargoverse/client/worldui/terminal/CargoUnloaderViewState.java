package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.CargoUnloaderDisplaySnapshot;

public record CargoUnloaderViewState(long revision,
    CargoUnloaderDisplaySnapshot snapshot, long animationKey)
    implements WorldUiViewState {
    public CargoUnloaderViewState {
        snapshot = snapshot == null ? CargoUnloaderDisplaySnapshot.EMPTY : snapshot;
    }
}
