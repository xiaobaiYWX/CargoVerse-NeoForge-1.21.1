package cn.or15.cargoverse.client.trademap;

import java.util.List;

/** One range-query snapshot reused by every overlay pass in a render frame. */
record TradeMapVisibleMarkers(List<TradeMapStructureMarker> structures,
                              List<TradeMapTradePointMarker> tradePoints,
                              List<TradeMapNavigationMarker> navigation) {
    static final TradeMapVisibleMarkers EMPTY = new TradeMapVisibleMarkers(
        List.of(), List.of(), List.of());

    TradeMapVisibleMarkers {
        structures = structures == null ? List.of() : List.copyOf(structures);
        tradePoints = tradePoints == null ? List.of() : List.copyOf(tradePoints);
        navigation = navigation == null ? List.of() : List.copyOf(navigation);
    }
}
