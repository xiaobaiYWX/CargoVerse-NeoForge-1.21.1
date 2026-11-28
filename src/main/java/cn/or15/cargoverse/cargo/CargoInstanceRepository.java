package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Collection;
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

    /** Builder records remain ledger-owned; callers mutating a job mark that record dirty. */
    public CompoundTag builderJob(long id) { return data.builderJob(id); }
    public Collection<CompoundTag> builderJobs() { return data.builderJobs(); }
    public void putBuilderJob(long id, CompoundTag job) { data.putBuilderJob(id, job); }
    public CompoundTag removeBuilderJob(long id) { return data.removeBuilderJob(id); }
    public void markBuilderJobsChanged() { data.setDirty(); }

    /** Identity ownership and durable release intents share the asset ledger. */
    public Long livingOwner(UUID id) { return data.livingOwner(id); }
    public static Long livingOwner(ServerLevel level, UUID id) { return CargoContainerSavedData.get(level).livingOwner(id); }
    public Map<UUID, CompoundTag> livingReleases(int budget) { return data.livingReleases(budget); }
    public void beginLivingRelease(UUID token, CompoundTag row) { data.beginLivingRelease(token, row); }
    public void completeLivingRelease(UUID token) { data.completeLivingRelease(token); }
    public void persistLivingTransfer() { data.persistLivingTransfer(level); }

    public long allocateId() { return data.allocateId(); }
    public boolean canStore(long id) { return data.canStore(id); }

    /** Last committed state only; derived-state maintenance must not advance transport simulation. */
    public CargoContainerInstance peekById(long containerId) {
        return data.get(containerId);
    }

    public CargoContainerInstance findById(long containerId) {
        return settle(data.get(containerId));
    }

    public CargoContainerInstance findOwnedById(UUID ownerId, long containerId) {
        CargoContainerInstance asset = findById(containerId);
        return asset == null || !asset.ownerId().equals(ownerId) ? null : asset;
    }

    public CargoContainerInstance findAt(BlockPos pos) {
        Map.Entry<Long, CargoPhysicalState> found = CargoPhysicsAdapters.current().findContainerAt(level, data, pos);
        return found == null ? null : findById(found.getKey());
    }

    /** Inspection does not advance environmental/impact simulation. */
    public CargoContainerInstance peekAt(BlockPos pos) {
        var found = CargoPhysicsAdapters.current().findContainerAt(level, data, pos);
        return found == null ? null : peekById(found.getKey());
    }

    private CargoContainerInstance settle(CargoContainerInstance asset) {
        if(!cn.or15.cargoverse.cargo.transport.CargoTransportService.needsUpdates(asset)) return asset;
        var previous=asset.load().content().session().state().previous();
        long now=level.getServer().overworld().getGameTime();
        if(!cn.or15.cargoverse.cargo.transport.CargoTransportService.inTransfer()
            && previous!=null && now-previous.tick()<20) return asset;
        var physical=asset.physical();
        var dimension=physical==null?null:net.minecraft.resources.ResourceLocation.tryParse(physical.dimensionId());
        var ownerLevel=dimension==null?null:level.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,dimension));
        var updated=ownerLevel==null?asset.withLoad(asset.load().withContent(asset.load().content().withSession(asset.load().content().session().paused())))
            :cn.or15.cargoverse.cargo.transport.CargoTransportService.beforeTransfer(ownerLevel,asset);
        if(!updated.equals(asset)) save(updated);
        return updated;
    }

    public List<CargoSpatialIndex.IndexedCargo> queryPhysicalBounds(double minX, double minY, double minZ,
                                                                    double maxX, double maxY, double maxZ) {
        return CargoSpatialIndex.query(level, data, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public List<CargoContainerInstance> ownedBy(UUID ownerId) { return data.ownedBy(ownerId); }
    public List<CargoContainerInstance> scheduledTransports() { return data.scheduledTransports(); }
    public List<CargoContainerInstance> invalid() { return data.invalid(); }
    public List<CargoContainerInstance> pollMaintenance(int budget) { return data.pollMaintenance(budget); }
    public boolean isRemovalPending(long id) { return data.isRemovalPending(id); }
    public CargoAssetActivity observeActivity(long id, long now, boolean unloaded, boolean ownerOnline) {
        return data.observeActivity(id, now, unloaded, ownerOnline);
    }
    public void recordOwnerOnline(UUID owner, long now) { data.recordOwnerOnline(owner, now); }
    public long transportScheduleVersion() { return data.transportScheduleVersion(); }
    public CargoContainerDispatchPoints.Usage dispatchPointUsage(UUID ownerId, String licenseLevel) {
        return CargoContainerDispatchPoints.usage(data.ownedBy(ownerId), licenseLevel);
    }

    /** Includes building, invalid and pending-removal assets until the ledger actually removes them. */
    public boolean ownsStarterContainer(UUID ownerId) {
        return data.ownedBy(ownerId).stream().anyMatch(CargoContainerInstance::starterContainer);
    }

    public void save(CargoContainerInstance asset) {
        CargoContainerInstance previous = asset == null ? null : data.get(asset.containerId());
        if(previous!=null && asset.load().content()!=null && (!java.util.Objects.equals(previous.physical(),asset.physical())
            || previous.isActive()!=asset.isActive() || previous.load().isActive()!=asset.load().isActive()))
            asset=asset.withLoad(asset.load().withContent(asset.load().content().withSession(asset.load().content().session().paused())));
        if (!data.put(asset)) return;
        cn.or15.cargoverse.cargo.transport.CargoTransportService.onSaved(level,asset);
        if (asset.physical() == null) CargoSpatialIndex.remove(level, asset.containerId());
        else if(previous==null || !java.util.Objects.equals(previous.physical(),asset.physical()))
            CargoSpatialIndex.upsert(level, asset.containerId(), asset.physical());
        if (derivedPhysicalStateChanged(previous, asset)) {
            data.queuePhysicalRefresh(asset.containerId());
        }
    }

    // Called by the deletion service after it has selected the physical owning level.
    public void discardConstruction(long id) {
        var asset = data.get(id);
        if (asset != null && "building".equals(asset.status()) && asset.physical() == null) remove(id);
    }

    void remove(long containerId) {
        CargoPhysicalRefreshService.forget(level.getServer(), containerId);
        cn.or15.cargoverse.cargo.transport.CargoTransportService.forgetMotion(level,containerId);
        CargoSpatialIndex.remove(level, containerId);
        data.remove(containerId);
    }

    void queuePhysicalRemoval(long containerId) {
        CargoContainerInstance asset = data.get(containerId);
        if (asset == null) return;
        String dimensionId = asset.physical() != null
            ? asset.physical().dimensionId() : level.dimension().location().toString();
        data.put(asset.withStatus("pending_removal", "physical_removal_pending")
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
        if(Double.compare(previous.totalMass(),current.totalMass())!=0) return true;
        if(previous.load()==current.load() || previous.load().content()!=null && current.load().content()!=null
            && previous.load().content().transport()==current.load().content().transport()) return false;
        return !CargoDecalPresentation.of(previous).equals(CargoDecalPresentation.of(current));
    }
}
