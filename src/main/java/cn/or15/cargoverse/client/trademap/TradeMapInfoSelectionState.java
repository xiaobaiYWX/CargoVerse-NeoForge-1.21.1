package cn.or15.cargoverse.client.trademap;

import java.util.List;

/** Keeps one clicked trade-point details panel open until it is toggled or dismissed. */
final class TradeMapInfoSelectionState {
    private String instanceId;

    void toggle(TradeMapTradePointMarker marker) {
        String selected = marker == null ? null : marker.instanceId();
        this.instanceId = selected != null && selected.equals(this.instanceId)
            ? null : selected;
    }

    TradeMapTradePointMarker selected(List<TradeMapTradePointMarker> markers) {
        if (this.instanceId == null || markers == null) return null;
        for (TradeMapTradePointMarker marker : markers) {
            if (this.instanceId.equals(marker.instanceId())) return marker;
        }
        clear();
        return null;
    }

    boolean isSelected() {
        return this.instanceId != null;
    }

    void clear() {
        this.instanceId = null;
    }
}
