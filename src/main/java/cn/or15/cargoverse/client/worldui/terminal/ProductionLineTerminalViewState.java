package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity.SpecialOrderView;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;

import java.util.List;

public record ProductionLineTerminalViewState(long revision,
                                               boolean bound,
                                               List<SpecialOrderView> orders,
                                               int selectedOrder,
                                               long seconds,
                                               long animationKey)
    implements WorldUiViewState {
    public ProductionLineTerminalViewState {
        orders = List.copyOf(orders == null ? List.of() : orders);
        selectedOrder = orders.isEmpty() ? 0
            : Math.max(0, Math.min(selectedOrder, orders.size() - 1));
    }

    public SpecialOrderView selected() {
        return orders.isEmpty() ? null : orders.get(selectedOrder);
    }
}
