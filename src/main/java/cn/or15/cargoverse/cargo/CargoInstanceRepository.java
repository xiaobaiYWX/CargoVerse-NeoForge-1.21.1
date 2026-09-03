package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Narrow access facade over the single container runtime authority. */
public final class CargoInstanceRepository {
    private final ServerLevel level;
    private final CargoContainerSavedData data;

    private CargoInstanceRepository(ServerLevel level) {
        this.level = level;
        this.data = CargoContainerSavedData.get(level);
    }

    public static CargoInstanceRepository get(ServerLevel level) {
        if (level == null) throw new IllegalArgumentException("level");
        return new CargoInstanceRepository(level);
    }

    public static void tickSpatialIndexes(MinecraftServer server) {
        if (server != null) CargoSpatialIndex.tick(server, CargoContainerSavedData.get(server.overworld()));
    }

    public long allocateId() { return data.allocateId(); }

    public CargoContainerInstance findById(long containerId) {
        return data.get(containerId);
    }

    public CargoContainerInstance findOwnedById(UUID ownerId, long containerId) {
        CargoContainerInstance asset = data.get(containerId);
        return asset == null || !asset.ownerId().equals(ownerId) ? null : asset;
    }

    public CargoContainerInstance findAt(BlockPos pos) {
        Map.Entry<Long, CargoPhysicalState> found = CargoPhysicsAdapters.current().findContainerAt(level, data, pos);
        return found == null ? null : data.get(found.getKey());
    }

    public List<CargoSpatialIndex.IndexedCargo> queryPhysicalBounds(double minX, double minY, double minZ,
                                                                    double maxX, double maxY, double maxZ) {
        return CargoSpatialIndex.query(level, data, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public List<CargoContainerInstance> ownedBy(UUID ownerId) { return data.ownedBy(ownerId); }
    public List<CargoContainerInstance> scheduledAffixes() { return data.scheduledAffixes(); }
    public List<CargoContainerInstance> invalid() { return data.invalid(); }
    public List<CargoContainerInstance> burning() { return data.burning(); }
    public List<CargoContainerInstance> cleanupCandidates(int budget) { return data.cleanupCandidates(budget); }
    public long affixScheduleVersion() { return data.affixScheduleVersion(); }
    public CargoContainerDispatchPoints.Usage dispatchPointUsage(UUID ownerId, String licenseLevel) {
        return CargoContainerDispatchPoints.usage(data.ownedBy(ownerId), licenseLevel);
    }

    public void save(CargoContainerInstance asset) {
        CargoContainerInstance previous = asset == null ? null : data.get(asset.containerId());
        data.put(asset);
        if (asset == null || asset.containerId() <= 0L) return;
        if (asset.physical() == null) CargoSpatialIndex.remove(level, asset.containerId());
        else CargoSpatialIndex.upsert(level, asset.containerId(), asset.physical());
        if (derivedPhysicalStateChanged(previous, asset)) {
            data.queuePhysicalRefresh(asset.containerId());
        }
    }

    public void removeOwned(UUID ownerId, long containerId) {
        CargoContainerInstance asset = data.get(containerId);
        if (asset != null && asset.ownerId().equals(ownerId)) data.remove(containerId);
    }

    public void remove(long containerId) { data.remove(containerId); }

    public void queuePhysicalRemoval(long containerId) {
        CargoContainerInstance asset = data.get(containerId);
        if (asset == null) return;
        String dimensionId = asset != null && asset.physical() != null
            ? asset.physical().dimensionId() : level.dimension().location().toString();
        save(asset.withStatus("pending_removal", "physical_removal_pending")
            .withStatusSince(System.currentTimeMillis()));
        data.queueRemoval(containerId, dimensionId);
    }

    public List<CargoContainerSavedData.CargoPhysicalRemoval> pollPendingPhysicalRemovals(int budget) {
        return data.pollPendingRemovals(budget);
    }

    public void queuePhysicalRefresh(long containerId) { data.queuePhysicalRefresh(containerId); }
    public void completePhysicalRefresh(long containerId) { data.completePhysicalRefresh(containerId); }
    public List<Long> pollPendingPhysicalRefreshes(int budget) {
        return data.pollPendingPhysicalRefreshes(budget);
    }

    public void attachPhysical(long containerId, CargoPhysicalState physical) {
        CargoContainerInstance asset = data.get(containerId);
        if (asset != null) save(asset.withPhysical(physical));
    }

    public void clearPhysical(long containerId) {
        CargoContainerInstance asset = data.get(containerId);
        if (asset != null) save(asset.withPhysical(null));
    }

    private static boolean derivedPhysicalStateChanged(CargoContainerInstance previous,
                                                       CargoContainerInstance current) {
        if (current == null || current.physical() == null) return false;
        if (previous == null || !java.util.Objects.equals(previous.physical(), current.physical())) return true;
        return Double.compare(previous.totalMass(), current.totalMass()) != 0
            || !previous.load().cargoGood().equals(current.load().cargoGood())
            || !previous.load().affixIdsRaw().equals(current.load().affixIdsRaw());
    }
}
