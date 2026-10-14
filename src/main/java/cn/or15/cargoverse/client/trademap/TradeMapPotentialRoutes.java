package cn.or15.cargoverse.client.trademap;

import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Read-only suggestions from owned cargo and already discovered trade points. */
public final class TradeMapPotentialRoutes {
    private TradeMapPotentialRoutes() {
    }

    static List<Route> select(Map<String, Long> cargoUnits,
                              Collection<TradeMapTradePointMarker> markers,
                              Vec3 origin) {
        Map<String, TradeMapTradePointMarker> closest = new HashMap<>();
        for (var marker : markers) {
            for (String good : marker.consumedCargoGoods()) {
                if (cargoUnits.getOrDefault(good, 0L) <= 0L) continue;
                var previous = closest.get(good);
                if (previous == null || distance(marker, origin) < distance(previous, origin)
                    || distance(marker, origin) == distance(previous, origin)
                        && marker.instanceId().compareTo(previous.instanceId()) < 0) {
                    closest.put(good, marker);
                }
            }
        }
        return cargoUnits.entrySet().stream()
            .filter(entry -> entry.getValue() > 0L)
            .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()))
            .limit(3).map(entry -> {
                var point = closest.get(entry.getKey());
                if (point == null) {
                    return new Route(entry.getKey(), entry.getValue(),
                        Component.empty(), 0.0D, List.of(), false, "");
                }
                return new Route(entry.getKey(), entry.getValue(), point.mapName(),
                    Math.sqrt(distance(point, origin)), point.outputCargoGoods(), true,
                    point.instanceId());
            }).toList();
    }

    private static double distance(TradeMapTradePointMarker marker, Vec3 origin) {
        double x = marker.position().getX() - origin.x;
        double z = marker.position().getZ() - origin.z;
        return x * x + z * z;
    }

    public record Route(String cargoGood, long units, Component destination,
                        double distance, List<String> sales, boolean demandKnown,
                        String destinationId) {
    }
}
