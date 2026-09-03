package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.CargoManufacturingPlatformDisplaySnapshot;

public record CargoManufacturingPlatformViewState(
    long revision, boolean bound,
    CargoManufacturingPlatformDisplaySnapshot snapshot,
    long animationKey
) implements WorldUiViewState {
    public CargoManufacturingPlatformViewState {
        snapshot = snapshot == null
            ? CargoManufacturingPlatformDisplaySnapshot.EMPTY : snapshot;
    }
}
