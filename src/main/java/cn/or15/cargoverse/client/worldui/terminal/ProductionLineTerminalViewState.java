package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.ProductionLineView;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.trade.production.TradePointProductionLayout;

import java.util.List;

public record ProductionLineTerminalViewState(long revision,
                                               boolean bound,
                                               List<ProductionLineView> lines,
                                               int selectedLine,
                                               List<String> lineSlots,
                                               int selectedSlot,
                                               long seconds,
                                               long animationKey)
    implements WorldUiViewState {
    public ProductionLineTerminalViewState {
        lines = List.copyOf(lines);
        selectedLine = lines.isEmpty() ? 0
            : Math.max(0, Math.min(selectedLine, lines.size() - 1));
        lineSlots = lineSlots == null ? List.of() : List.copyOf(lineSlots);
        selectedSlot = Math.max(0, Math.min(selectedSlot,
            TradePointProductionLayout.SLOT_COUNT - 1));
    }
}
