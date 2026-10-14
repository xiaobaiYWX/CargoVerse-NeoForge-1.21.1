package cn.or15.cargoverse.client.trademap;

import java.util.UUID;
import java.util.function.Function;

/** Personal client-session selection, independent of map views and marker caches. */
final class TradeMapNavigationSession {
    private TradeMapSelectableMarker.Reference destination;
    private UUID playerId;

    void select(TradeMapSelectableMarker marker, UUID playerId) {
        this.destination = marker.reference();
        this.playerId = playerId;
    }

    TradeMapNavigationDestination resolve(UUID currentPlayer,
        Function<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> lookup) {
        if (destination == null) return null;
        if (currentPlayer == null || !currentPlayer.equals(playerId)) {
            clear();
            return null;
        }
        var marker = lookup.apply(destination);
        if (marker == null) {
            clear();
            return null;
        }
        return TradeMapNavigationDestination.from(marker);
    }

    void clear() {
        destination = null;
        playerId = null;
    }
}
