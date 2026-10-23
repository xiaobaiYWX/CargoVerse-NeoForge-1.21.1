package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTransferSnapshot;

/** Client view state for the management-authorized warehouse console. */
public record PlayerWarehouseManagementViewState(
    long revision,
    boolean bound,
    cn.or15.cargoverse.playertrade.PlayerWarehouseType warehouseType,
    PlayerWarehouseTransferSnapshot snapshot,
    long animationKey
) implements WorldUiViewState {
    public PlayerWarehouseManagementViewState {
        snapshot = snapshot == null
            ? PlayerWarehouseTransferSnapshot.EMPTY : snapshot;
    }
}
