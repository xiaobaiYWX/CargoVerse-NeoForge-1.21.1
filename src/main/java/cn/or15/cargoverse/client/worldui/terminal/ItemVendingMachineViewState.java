package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.ItemVendingMachineDisplaySnapshot;

public record ItemVendingMachineViewState(
    long revision, boolean bound,
    ItemVendingMachineDisplaySnapshot snapshot,
    long animationKey
) implements WorldUiViewState {
    public ItemVendingMachineViewState {
        snapshot = snapshot == null
            ? ItemVendingMachineDisplaySnapshot.EMPTY : snapshot;
    }
}
