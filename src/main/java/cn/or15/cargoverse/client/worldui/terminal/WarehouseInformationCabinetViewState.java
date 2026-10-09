package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;

import java.util.List;

public record WarehouseInformationCabinetViewState(
    long revision,
    boolean bound,
    List<String> acquisitionGoods,
    List<TradePointSupplyEntry> outputEntries,
    int page,
    boolean inputMode,
    long animationKey
) implements WorldUiViewState {
    public WarehouseInformationCabinetViewState {
        acquisitionGoods = acquisitionGoods == null ? List.of() : List.copyOf(acquisitionGoods);
        outputEntries = outputEntries == null ? List.of() : List.copyOf(outputEntries);
        page = Math.max(0, page);
    }

    public int selectedEntryCount() {
        return inputMode ? acquisitionGoods.size() : outputEntries.size();
    }

    public int selectedPage() {
        return page;
    }

    public String selectedModeLabel() {
        return inputMode ? "收购" : "出售";
    }
}
