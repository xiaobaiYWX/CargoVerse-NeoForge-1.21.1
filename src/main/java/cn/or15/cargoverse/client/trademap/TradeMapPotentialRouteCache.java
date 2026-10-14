package cn.or15.cargoverse.client.trademap;

import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** One-second suggestions cache; invalidated whenever the map session or trade data changes. */
final class TradeMapPotentialRouteCache {
    private static final long REFRESH_TICKS = 20L;
    private long refreshedAt = Long.MIN_VALUE;
    private Map<String, Long> cargo = Map.of();
    private List<TradeMapPotentialRoutes.Route> routes = List.of();

    List<TradeMapPotentialRoutes.Route> get(Map<String, Long> cargoUnits, long tick,
        Vec3 origin, Collection<TradeMapTradePointMarker> markers) {
        if (refreshedAt == Long.MIN_VALUE || tick < refreshedAt
            || tick - refreshedAt >= REFRESH_TICKS || !cargo.equals(cargoUnits)) {
            cargo = Map.copyOf(cargoUnits);
            routes = TradeMapPotentialRoutes.select(cargo, markers, origin);
            refreshedAt = tick;
        }
        return routes;
    }

    void invalidate() {
        refreshedAt = Long.MIN_VALUE;
        cargo = Map.of();
        routes = List.of();
    }
}
