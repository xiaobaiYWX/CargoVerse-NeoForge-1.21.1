package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.worldui.terminal.WarehouseInformationEntry;

import java.util.List;

public record WarehouseInformationCabinetViewState(
    long revision,
    boolean bound,
    List<WarehouseInformationEntry> entries,
    int page,
    boolean inputMode,
    long animationKey
) implements WorldUiViewState {
    public WarehouseInformationCabinetViewState {
        entries = entries == null ? List.of() : List.copyOf(entries);
        page = Math.max(0, page);
    }

    public int selectedEntryCount() {
        return entries.size();
    }

    public int selectedPage() {
        return page;
    }

    public String selectedModeLabel() {
        return inputMode ? "收购" : "销售商品";
    }
}
