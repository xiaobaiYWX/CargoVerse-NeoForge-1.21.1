package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.locator.CargoLocatorService;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Manual discovery and direct tracking for trade terminals. */
public final class CargoTerminalDetectionService {
    private CargoTerminalDetectionService() {}

    public static boolean contains(AABB bounds, Vec3 point) {
        return point.x >= bounds.minX && point.x <= bounds.maxX
            && point.y >= bounds.minY && point.y <= bounds.maxY
            && point.z >= bounds.minZ && point.z <= bounds.maxZ;
    }

    private static Candidate nearest(ServerLevel level, CargoInstanceRepository repository,
                                     AABB bounds, Vec3 center, Candidate best) {
        for (var candidate : repository.queryPhysicalBounds(bounds.minX, bounds.minY, bounds.minZ,
            bounds.maxX, bounds.maxY, bounds.maxZ)) {
            best = consider(level, repository, bounds, center, candidate.containerId(), best);
        }
        // A moving cargo may have entered the region since the spatial index last sampled it.
        for (long id : CargoPhysicsAdapters.current().containersIntersecting(level, bounds)) {
            best = consider(level, repository, bounds, center, id, best);
        }
        return best;
    }

    private static Candidate consider(ServerLevel level, CargoInstanceRepository repository, AABB bounds,
                                      Vec3 center, long id, Candidate best) {
        Vec3 position = position(level, repository, repository.peekById(id));
        if (position == null || !contains(bounds, position)) return best;
        double distance = position.distanceToSqr(center);
        if (best == null || distance < best.distance() || distance == best.distance() && id < best.id()) {
            return new Candidate(id, distance);
        }
        return best;
    }

    private static Vec3 position(ServerLevel level, CargoInstanceRepository repository, CargoContainerInstance asset) {
        if (asset == null || asset.physical() == null || repository.isRemovalPending(asset.containerId())) return null;
        var physical = asset.physical();
        if (!physical.dimensionId().equals(level.dimension().location().toString())) return null;
        return CargoPhysicsAdapters.current().containerCenter(level, physical);
    }

    private record Candidate(long id, double distance) {}

    /** A terminal's runtime selection. Only a manual scan can acquire or replace it. */
    public static final class Selection {
        private long id;

        public void scan(ServerLevel level, AABB bounds) {
            var best = nearest(level, CargoInstanceRepository.get(level), bounds, bounds.getCenter(), null);
            id = best == null ? 0 : best.id();
        }

        public void scan(ServerLevel level, List<CargoLocatorService.ResolvedLocator> points) {
            var repository = CargoInstanceRepository.get(level);
            Candidate best = null;
            for (var point : points) best = nearest(level, repository, point.bounds(), point.center(), best);
            id = best == null ? 0 : best.id();
        }

        public CargoContainerInstance current(ServerLevel level, Predicate<Vec3> inArea) {
            if (id == 0) return null;
            var repository = CargoInstanceRepository.get(level);
            var asset = repository.peekById(id);
            Vec3 center = position(level, repository, asset);
            if (center != null && inArea.test(center)) return asset;
            clear();
            return null;
        }

        public void clear() {
            id = 0;
        }
    }
}
