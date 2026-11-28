package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** Client view of the saved waypoint, independent of map views and marker caches. */
final class TradeMapNavigationSession {
    private PlayerNavigationWaypoint waypoint;

    void set(PlayerNavigationWaypoint waypoint) {
        this.waypoint = waypoint;
    }

    PlayerNavigationWaypoint select(TradeMapSelectableMarker marker, ResourceLocation dimension) {
        var target = new NavigationTarget(dimension, marker.position(), marker.mapName().getString());
        waypoint = switch (marker) {
            case TradeMapTradePointMarker point -> new PlayerNavigationWaypoint(
                target, point.instanceId(), null, point.prosperityLevel(), point.ownerId());
            case TradeMapStructureMarker structure -> new PlayerNavigationWaypoint(
                target, structure.instanceId(), structure.structureId(), 0, null);
        };
        return waypoint;
    }

    TradeMapNavigationDestination resolve(ResourceLocation dimension,
        Function<TradeMapSelectableMarker.Reference, TradeMapSelectableMarker> lookup) {
        var reference = reference(dimension);
        if (reference == null) return null;
        var marker = lookup.apply(reference);
        return marker == null ? TradeMapNavigationDestination.from(waypoint) : TradeMapNavigationDestination.from(marker);
    }

    TradeMapSelectableMarker.Reference reference(ResourceLocation dimension) {
        if (waypoint == null || !waypoint.target().dimension().equals(dimension)) return null;
        var kind = waypoint.structureId() == null
            ? TradeMapSelectableMarker.Kind.TRADE_POINT : TradeMapSelectableMarker.Kind.STRUCTURE;
        return new TradeMapSelectableMarker.Reference(kind, waypoint.markerId());
    }

    PlayerNavigationWaypoint refresh(ResourceLocation dimension, TradeMapSelectableMarker marker) {
        if (marker == null) return null;
        var previous = waypoint;
        var latest = select(marker, dimension);
        return latest.equals(previous) ? null : latest;
    }
}
