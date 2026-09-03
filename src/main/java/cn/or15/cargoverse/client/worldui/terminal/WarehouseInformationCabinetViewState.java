package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.network.dto.TradePointSupplyEntry;

import java.util.List;

public record WarehouseInformationCabinetViewState(
    long revision,
    boolean bound,
    List<TradePointSupplyEntry> inputEntries,
    List<TradePointSupplyEntry> outputEntries,
    int inputPage,
    int outputPage,
    boolean inputSelected,
    long animationKey
) implements WorldUiViewState {
    public WarehouseInformationCabinetViewState {
        inputEntries = inputEntries == null ? List.of() : List.copyOf(inputEntries);
        outputEntries = outputEntries == null ? List.of() : List.copyOf(outputEntries);
        inputPage = Math.max(0, inputPage);
        outputPage = Math.max(0, outputPage);
    }

    public List<TradePointSupplyEntry> selectedEntries() {
        return inputSelected ? inputEntries : outputEntries;
    }

    public int selectedPage() {
        return inputSelected ? inputPage : outputPage;
    }

    public String selectedModeLabel() {
        return inputSelected ? "INPUT" : "OUTPUT";
    }
}
