package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.playertrade.PlayerWarehouseRow;
import java.util.List;

public record PlayerWarehouseInformationCabinetViewState(long revision, boolean bound,
    List<PlayerWarehouseRow> rows, int page, boolean saleMode, long animationKey)
    implements WorldUiViewState {
    public PlayerWarehouseInformationCabinetViewState {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
}
