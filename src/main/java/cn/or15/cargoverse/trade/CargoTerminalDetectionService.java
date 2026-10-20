package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoSpatialIndex;
import cn.or15.cargoverse.locator.CargoLocatorService;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Selects the single cargo container recognized by a transfer terminal. */
public final class CargoTerminalDetectionService {
    private CargoTerminalDetectionService() {}

    public static CargoContainerInstance detect(ServerLevel level,
        PlayerCargoTerminalBlockEntity terminal) {
        if (level == null || terminal == null || terminal.operationArea() == null) return null;
        return detect(level, terminal.areaBounds());
    }

    /** Shared by public and management terminals; no ownership-based reselection. */
    public static CargoContainerInstance detect(ServerLevel level, net.minecraft.world.phys.AABB bounds) {
        if (level == null || bounds == null) return null;
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        Vec3 center = bounds.getCenter();
        CargoSpatialIndex.IndexedCargo best = null;
        double bestDistance = Double.MAX_VALUE;
        for (CargoSpatialIndex.IndexedCargo candidate
            : repository.queryPhysicalBounds(bounds.minX, bounds.minY,
                bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ)) {
            double distance = distanceSquared(candidate, center);
            if (isBetter(candidate, distance, best, bestDistance)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best == null ? null : repository.findById(best.containerId());
    }

    public static CargoContainerInstance detect(ServerLevel level,
        List<CargoLocatorService.ResolvedLocator> points) {
        if (level == null || points == null || points.isEmpty()) return null;
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoSpatialIndex.IndexedCargo best = null;
        double bestDistance = Double.MAX_VALUE;
        for (CargoLocatorService.ResolvedLocator point : points) {
            var bounds = point.bounds();
            for (CargoSpatialIndex.IndexedCargo candidate
                : repository.queryPhysicalBounds(bounds.minX, bounds.minY,
                    bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ)) {
                double distance = distanceSquared(candidate, point.center());
                if (isBetter(candidate, distance, best, bestDistance)) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
        }
        return best == null ? null : repository.findById(best.containerId());
    }

    private static boolean isBetter(CargoSpatialIndex.IndexedCargo candidate,
                                    double distance,
                                    CargoSpatialIndex.IndexedCargo current,
                                    double currentDistance) {
        int comparison = Double.compare(distance, currentDistance);
        return comparison < 0 || comparison == 0 && (current == null
            || candidate.containerId() < current.containerId());
    }

    private static double distanceSquared(CargoSpatialIndex.IndexedCargo cargo,
                                          Vec3 point) {
        double dx = cargo.x() - point.x;
        double dy = cargo.y() - point.y;
        double dz = cargo.z() - point.z;
        return dx * dx + dy * dy + dz * dz;
    }
}
