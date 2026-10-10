package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity.DeliveryOrderView;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;

import java.util.List;

public record SpecialOrderDeliveryTerminalViewState(long revision, boolean bound,
                                                      List<DeliveryOrderView> orders,
                                                      int selectedOrder,
                                                      long animationKey)
    implements WorldUiViewState {
    public SpecialOrderDeliveryTerminalViewState {
        orders = List.copyOf(orders == null ? List.of() : orders);
        selectedOrder = orders.isEmpty() ? 0
            : Math.max(0, Math.min(selectedOrder, orders.size() - 1));
    }

    public DeliveryOrderView selected() {
        return orders.isEmpty() ? null : orders.get(selectedOrder);
    }
}
