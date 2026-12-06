package cn.or15.cargoverse.client.trademap;

/** Keeps one clicked marker details panel open until explicitly dismissed. */
final class TradeMapInfoSelectionState {
    private TradeMapSelectableMarker.Reference selected;

    void select(TradeMapSelectableMarker marker) {
        this.selected = marker == null ? null : marker.reference();
    }

    TradeMapSelectableMarker.Reference selected() {
        return this.selected;
    }

    void clear() {
        this.selected = null;
    }
}
